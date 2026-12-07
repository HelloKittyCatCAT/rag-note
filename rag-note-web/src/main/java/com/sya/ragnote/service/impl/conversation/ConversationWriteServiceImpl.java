package com.sya.ragnote.service.impl.conversation;

import com.sya.ragnote.dao.conversation.ConversationDao;
import com.sya.ragnote.enums.result.ConversationResultEnum;
import com.sya.ragnote.exception.ServiceSystemException;
import com.sya.ragnote.service.conversation.ConversationWriteService;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ConversationWriteServiceImpl implements ConversationWriteService {
    private final ConversationDao dao;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(long ownerId, UUID id, String title) {
        if (dao.insert(ownerId, id, title) != 1) {
            throw new ServiceSystemException(ConversationResultEnum.NOT_FOUND);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(long ownerId, UUID id) {
        if (dao.delete(ownerId, id) != 1) {
            throw new ServiceSystemException(ConversationResultEnum.NOT_FOUND);
        }
    }
}
