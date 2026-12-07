package com.sya.ragnote.service.note;

import com.sya.ragnote.entity.note.*;
import java.util.List;
import java.util.UUID;

/** 在编排层取得业务锁并构建数据后，通过 Spring 代理集中写入数据库。 */
public interface NoteIndexWriteService {
    Note save(Note note, List<NoteChunk> chunks, long deadline);
    void delete(long ownerId, UUID noteId);
}
