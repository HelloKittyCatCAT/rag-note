package com.sya.ragnote.service.note;

import com.sya.ragnote.param.note.*;
import com.sya.ragnote.vo.common.PageVo;
import com.sya.ragnote.vo.note.*;

import java.io.InputStream;
import java.util.UUID;

/**
 * 笔记管理业务服务：面向接口提供上传、列表、详情和删除能力。
 *
 * <p>上传时协调 Markdown 解析、分块和向量化，再由 {@link NoteIndexService} 保存索引。
 * 问答所需的证据检索由 {@link NoteSearchService} 提供。
 */
public interface NoteService {
    /**
     * 在上传时间与并发限制内处理 Markdown，完成索引后返回笔记元数据。
     * 本人相同文件内容的重复上传复用已有笔记。
     *
     * @param ownerId 已认证的笔记所有者编号
     * @param param 可选标题等上传参数
     * @param content 由调用方管理生命周期的文件输入流
     * @param filename 用于检查 Markdown 扩展名及推导默认标题的原始文件名
     * @return 笔记元数据，包含是否复用已有笔记的标记
     */
    NoteVo upload(long ownerId, UploadNoteParam param, InputStream content, String filename);

    /** 校验账号状态并分页查询本人笔记元数据。 */
    PageVo<NoteVo> list(long ownerId, QueryNoteParam param);

    /** 查询指定本人笔记的详情，包含保存的 Markdown 原文。 */
    NoteDetailVo detail(long ownerId, UUID noteId);

    /** 校验账号后删除本人笔记，由索引事务服务处理关联数据。 */
    void delete(long ownerId, UUID noteId);
}
