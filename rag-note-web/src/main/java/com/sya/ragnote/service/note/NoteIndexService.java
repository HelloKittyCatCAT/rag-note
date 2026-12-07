package com.sya.ragnote.service.note;

import com.sya.ragnote.entity.note.*;

import java.util.List;

/**
 * 笔记索引事务服务：负责已解析笔记、分块及向量的持久化与删除。
 *
 * <p>由 NoteService 在向量化完成后调用，获取 Redis 用户写锁，在事务外去重和校验配额，再由独立写入服务集中持久化。
 */
public interface NoteIndexService {
    /**
     * 持有用户写锁复查账号、重复内容及配额，再通过代理原子保存笔记和分块。
     *
     * @param note 待保存的笔记，包含所有者及内容哈希
     * @param chunks 已生成向量且关联到该笔记的分块
     * @param deadline 基于 {@link System#nanoTime()} 的截止时间
     * @return 本次保存的笔记，或并发请求已经保存的同内容笔记
     */
    Note saveIndexedNote(Note note, List<NoteChunk> chunks, long deadline);

    /** 在 Redis 用户写锁下校验所有者账号，再通过独立事务删除本人笔记。 */
    void delete(long ownerId, java.util.UUID noteId);
}
