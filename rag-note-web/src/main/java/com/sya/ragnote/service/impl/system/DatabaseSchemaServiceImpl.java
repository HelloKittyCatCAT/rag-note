package com.sya.ragnote.service.impl.system;

import com.sya.ragnote.config.RagProperties;
import com.sya.ragnote.dao.system.DatabaseSchemaDao;
import com.sya.ragnote.enums.result.NoteResultEnum;
import com.sya.ragnote.exception.ServiceSystemException;
import com.sya.ragnote.service.system.DatabaseSchemaService;

import org.springframework.stereotype.Service;

/**
 * 数据库向量结构检查实现：通过 DAO 读取实际维度，与当前嵌入模型配置比对。
 *
 * <p>供启动检查调用，发现不一致时抛出配置错误，由迁移或配置调整流程解决。
 */
@Service
public class DatabaseSchemaServiceImpl implements DatabaseSchemaService {
    private final DatabaseSchemaDao schema;
    private final RagProperties properties;

    /** 注入结构查询 DAO 和当前生效的模型配置。 */
    public DatabaseSchemaServiceImpl(DatabaseSchemaDao schema, RagProperties properties) {
        this.schema = schema;
        this.properties = properties;
    }

    /** 向量列维度缺失或与模型配置不匹配时，抛出向量配置不一致的业务异常。 */
    public void verifyEmbeddingDimensions() {
        Integer dimensions = schema.embeddingDimensions();
        if (dimensions == null
                || dimensions != properties.getModels().getEmbedding().getDimensions()) {
            throw new ServiceSystemException(NoteResultEnum.EMBEDDING_CONFIGURATION_MISMATCH);
        }
    }
}
