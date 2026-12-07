package com.sya.ragnote.service.note;

import com.sya.ragnote.dto.note.*;

import java.util.List;
import java.util.UUID;

/**
 * 问答证据检索服务：校验私人笔记范围、执行向量检索并复查来源有效性。
 *
 * <p>供普通笔记问答和研究工具调用，返回带出处的笔记片段，供后续回答生成使用。
 */
public interface NoteSearchService {
    /**
     * 校验账号与笔记归属，生成后续检索使用的范围。
     *
     * @param ownerId 已认证的笔记所有者编号
     * @param noteIds 为 null 时表示本人全库；显式空集合非法，指定编号须全部属于本人
     * @return 去重后的已校验范围，以及是否为空库的标记
     */
    NoteScope validateScope(long ownerId, List<UUID> noteIds);

    /** 在已校验范围内检索笔记分块，按分数、去重规则和证据长度预算筛选结果。 */
    List<NoteEvidence> search(long ownerId, NoteSearchQuery query);

    /** 返回回答前复查账号、笔记和分块，防止生成期间来源被删除或失去访问权限。 */
    void validateEvidence(long ownerId, List<NoteEvidence> evidence);
}
