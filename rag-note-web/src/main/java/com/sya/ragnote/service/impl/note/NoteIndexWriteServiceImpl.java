package com.sya.ragnote.service.impl.note;

import com.sya.ragnote.entity.note.*;
import java.util.List;
import java.util.UUID;
import com.sya.ragnote.service.note.NoteIndexWriteService;
import com.sya.ragnote.exception.ServiceSystemException;
import com.sya.ragnote.enums.result.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 仅负责数据库写入。编排层持锁等待本 Bean 的事务代理提交或回滚后再解锁。 */
@Service
@RequiredArgsConstructor
public class NoteIndexWriteServiceImpl implements NoteIndexWriteService {
    private final com.sya.ragnote.dao.note.NoteDao notes;
    private final com.sya.ragnote.dao.note.NoteChunkDao chunks;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Note save(Note note, List<NoteChunk> values, long deadline) {
        if (System.nanoTime() > deadline || Thread.currentThread().isInterrupted()) {
            throw new ServiceSystemException(ChatResultEnum.MODEL_TIMEOUT);
        }
        notes.insert(note);
        chunks.insertAll(values);
        if (System.nanoTime() > deadline || Thread.currentThread().isInterrupted()) {
            throw new ServiceSystemException(ChatResultEnum.MODEL_TIMEOUT);
        }
        return note;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(long ownerId, UUID noteId) {
        if (notes.deleteOwned(ownerId, noteId) != 1) {
            throw new ServiceSystemException(NoteResultEnum.NOTE_NOT_FOUND);
        }
    }
}
