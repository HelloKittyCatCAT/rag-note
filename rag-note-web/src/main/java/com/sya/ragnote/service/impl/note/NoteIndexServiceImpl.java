package com.sya.ragnote.service.impl.note;

import com.sya.ragnote.config.RagProperties;
import com.sya.ragnote.dao.note.*;
import com.sya.ragnote.dao.user.UserDao;
import com.sya.ragnote.entity.note.*;
import com.sya.ragnote.enums.result.*;
import com.sya.ragnote.exception.ServiceSystemException;
import com.sya.ragnote.service.note.NoteIndexService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * 笔记索引事务实现：将笔记主记录和全部已向量化分块作为一次写入提交。
 *
 * <p>由 NoteServiceImpl 完成耗时的解析与模型调用后进入本服务，再加锁检查账号、去重及配额。
 */
@Service
public class NoteIndexServiceImpl implements NoteIndexService {
    private final NoteDao notes;
    private final NoteChunkDao chunks;
    private final UserDao users;
    private final RagProperties properties;

    /** 注入笔记、分块和用户 DAO，以及上传配额配置。 */
    public NoteIndexServiceImpl(
            NoteDao notes, NoteChunkDao chunks, UserDao users, RagProperties properties) {
        this.notes = notes;
        this.chunks = chunks;
        this.users = users;
        this.properties = properties;
    }

    /** 锁定所有者后复查重复内容与配额，原子保存主记录和分块；超时或中断时回滚。 */
    @Transactional(rollbackFor = Exception.class)
    public Note saveIndexedNote(Note note, List<NoteChunk> values, long deadline) {
        // 锁定同一用户的写入，再检查去重和配额，防止两个并发上传都通过检查。
        var user = users.lockById(note.getOwnerId());
        if (user == null) throw new ServiceSystemException(AuthResultEnum.NOT_AUTHENTICATED);
        if (!user.isEnabled()) throw new ServiceSystemException(AuthResultEnum.ACCOUNT_DISABLED);
        Note existing = notes.findOwnedByHash(note.getOwnerId(), note.getContentSha256());
        if (existing != null) return existing;
        if (notes.countOwned(note.getOwnerId()) >= properties.getIngestion().getMaxNotes())
            throw new ServiceSystemException(NoteResultEnum.NOTE_QUOTA_EXCEEDED);
        if (System.nanoTime() > deadline || Thread.currentThread().isInterrupted())
            throw new ServiceSystemException(ChatResultEnum.MODEL_TIMEOUT);
        // 主记录和所有分块在同一事务提交，任一步失败都会一起回滚。
        notes.insert(note);
        chunks.insertAll(values);
        if (System.nanoTime() > deadline || Thread.currentThread().isInterrupted())
            throw new ServiceSystemException(ChatResultEnum.MODEL_TIMEOUT);
        return note;
    }

    /** 在事务内锁定并复查用户账号，再按所有者范围删除笔记；未匹配时抛出不存在错误。 */
    @Transactional(rollbackFor = Exception.class)
    public void delete(long ownerId, UUID id) {
        var user = users.lockById(ownerId);
        if (user == null) throw new ServiceSystemException(AuthResultEnum.NOT_AUTHENTICATED);
        if (!user.isEnabled()) throw new ServiceSystemException(AuthResultEnum.ACCOUNT_DISABLED);
        if (notes.deleteOwned(ownerId, id) == 0)
            throw new ServiceSystemException(NoteResultEnum.NOTE_NOT_FOUND);
    }
}
