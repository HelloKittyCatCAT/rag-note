package com.sya.ragnote.service.impl.note;

import com.sya.ragnote.config.RagProperties;
import com.sya.ragnote.constants.RedissonConstant;
import com.sya.ragnote.dao.note.*;
import com.sya.ragnote.dao.user.UserDao;
import com.sya.ragnote.entity.note.*;
import com.sya.ragnote.enums.result.*;
import com.sya.ragnote.exception.ServiceSystemException;
import com.sya.ragnote.lock.BusinessLocks;
import com.sya.ragnote.service.note.NoteIndexService;
import com.sya.ragnote.service.note.NoteIndexWriteService;
import java.util.*;
import org.springframework.stereotype.Service;

/**
 * 笔记索引事务实现：将笔记主记录和全部已向量化分块作为一次写入提交。
 *
 * <p>由 NoteServiceImpl 完成耗时的解析与模型调用后进入本服务，获取 Redis 用户写锁，完成校验后调用独立事务写入。
 */
@Service
public class NoteIndexServiceImpl implements NoteIndexService {
    private final NoteDao notes;
    private final UserDao users;
    private final RagProperties properties;
    private final BusinessLocks locks;
    private final NoteIndexWriteService writes;

    /** 注入笔记、分块和用户 DAO，以及上传配额配置。 */
    public NoteIndexServiceImpl(
            NoteDao notes, UserDao users, RagProperties properties,
            BusinessLocks locks, NoteIndexWriteService writes) {
        this.notes = notes;
        this.users = users;
        this.properties = properties;
        this.locks = locks;
        this.writes = writes;
    }

    /** 锁定所有者后复查重复内容与配额，原子保存主记录和分块；超时或中断时回滚。 */
    public Note saveIndexedNote(Note note, List<NoteChunk> values, long deadline) {
        try (var userLock = locks.acquire(RedissonConstant.USER_WRITES.formatted(note.getOwnerId()))) {
            // 同一用户的入库、删除及账号停用共用该锁，配额检查覆盖提交完成。
            var user = users.findById(note.getOwnerId());
            if (user == null) throw new ServiceSystemException(AuthResultEnum.NOT_AUTHENTICATED);
            if (!user.isEnabled()) throw new ServiceSystemException(AuthResultEnum.ACCOUNT_DISABLED);
            Note existing = notes.findOwnedByHash(note.getOwnerId(), note.getContentSha256());
            if (existing != null) return existing;
            if (notes.countOwned(note.getOwnerId()) >= properties.getIngestion().getMaxNotes())
                throw new ServiceSystemException(NoteResultEnum.NOTE_QUOTA_EXCEEDED);
            if (System.nanoTime() > deadline || Thread.currentThread().isInterrupted())
                throw new ServiceSystemException(ChatResultEnum.MODEL_TIMEOUT);
            return writes.save(note, values, deadline);
        }
    }

    /** 在 Redis 锁下复查用户账号，再按所有者范围删除笔记；未匹配时抛出不存在错误。 */
    public void delete(long ownerId, UUID id) {
        try (var userLock = locks.acquire(RedissonConstant.USER_WRITES.formatted(ownerId))) {
            var user = users.findById(ownerId);
            if (user == null) throw new ServiceSystemException(AuthResultEnum.NOT_AUTHENTICATED);
            if (!user.isEnabled()) throw new ServiceSystemException(AuthResultEnum.ACCOUNT_DISABLED);
            if (notes.findOwned(ownerId, id) == null) {
                throw new ServiceSystemException(NoteResultEnum.NOTE_NOT_FOUND);
            }
            writes.delete(ownerId, id);
        }
    }
}
