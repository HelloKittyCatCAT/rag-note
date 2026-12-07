package com.sya.ragnote.service.note;

import com.sya.ragnote.vo.note.LearningOverviewVo;

/**
 * 学习内容概览服务：依据本人笔记标题和章节汇总主题线索与统计覆盖范围。
 *
 * <p>概览描述已收录的内容，主题归类本身不代表用户对知识的掌握程度。
 */
public interface LearningOverviewService {
    /** 汇总本人笔记的总量、实际覆盖数量、截断标记及主题对应的笔记编号。 */
    LearningOverviewVo overview(long ownerId);
}
