package com.sya.ragnote.service.user;

import com.sya.ragnote.param.user.*;
import com.sya.ragnote.vo.auth.InvitationVo;
import com.sya.ragnote.vo.common.PageVo;
import com.sya.ragnote.vo.user.UserVo;

/**
 * 账号管理业务服务：初始化管理员、发放邀请码、分页查询用户及变更账号状态。
 *
 * <p>管理请求按操作人校验管理员权限，并保护当前管理员与最后一个启用的管理员账号。
 */
public interface UserService {
    /** 供启动初始化流程调用，仅在系统尚无管理员时创建初始管理员。 */
    void initializeAdmin(String username, String password);

    /** 校验操作人权限，创建有效期为 24 小时的邀请码并返回原始令牌。 */
    InvitationVo createInvitation(long operatorId);

    /** 修改目标账号启用状态；禁用时撤销其登录会话，并执行管理员保护规则。 */
    void updateStatus(long operatorId, UpdateUserStatusParam param);

    /** 校验操作人权限后分页查询用户资料。 */
    PageVo<UserVo> listUsers(long operatorId, QueryUserParam param);
}
