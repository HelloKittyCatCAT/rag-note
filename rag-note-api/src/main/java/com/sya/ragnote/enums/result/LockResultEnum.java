package com.sya.ragnote.enums.result;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum LockResultEnum implements ResultCode {
    RESOURCE_BUSY(43001, "资源正在处理，请稍后重试"),
    LOCK_INTERRUPTED(43002, "等待业务锁时请求被中断"),
    REDIS_UNAVAILABLE(43003, "业务锁服务暂不可用"),
    OUTER_TRANSACTION_NOT_ALLOWED(43004, "业务锁必须在数据库事务外获取");

    private final int code;
    private final String msg;
    public static String getMsg(int code) {
        for (var item : values()) if (item.code == code) return item.msg;
        return "";
    }
}
