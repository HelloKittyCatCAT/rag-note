package com.sya.ragnote.service.profile;

import com.sya.ragnote.param.profile.SaveProfileParam;
import com.sya.ragnote.vo.profile.ProfileVo;
import com.sya.ragnote.vo.profile.ProfileSuggestionVo;
import java.util.UUID;

/**
 * 个人学习画像服务：保存用户确认的学习目标、讲解偏好及启用状态。
 *
 * <p>会话上下文服务读取画像以调整回答方式；从历史提取的建议由用户审阅后另行保存。
 */
public interface ProfileService {
    /** 查询本人画像，未设置时返回关闭且内容为空的默认画像。 */
    ProfileVo get(long ownerId);

    /** 保存本人主动确认的画像内容及启用状态。 */
    ProfileVo save(long ownerId, SaveProfileParam param);

    /** 根据本人指定会话的近期用户原话生成可追溯建议，供用户确认。 */
    ProfileSuggestionVo suggest(long ownerId, UUID conversationId);

    /** 删除本人已保存的画像。 */
    void delete(long ownerId);
}
