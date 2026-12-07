package com.sya.ragnote.service.system;

/**
 * 数据库结构兼容性检查服务：供启动校验流程核对向量存储与模型配置。
 *
 * <p>查询数据库的结构信息并验证兼容性，结构变更仍由数据库迁移流程负责。
 */
public interface DatabaseSchemaService {
    /** 校验分块向量列的维度是否与当前嵌入模型配置一致，不一致时拒绝通过检查。 */
    void verifyEmbeddingDimensions();
}
