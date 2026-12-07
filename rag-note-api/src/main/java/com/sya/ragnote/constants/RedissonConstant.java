package com.sya.ragnote.constants;

/** 所有写入口共用这些锁键。此应用按用户隔离数据，动态用户编号来自认证上下文。 */
public final class RedissonConstant {
    public static final String ACCOUNT_MANAGEMENT = "rag-note:lock:account-management";
    public static final String INVITATION = "rag-note:lock:invitation:%s";
    public static final String USERNAME = "rag-note:lock:username:%s";
    public static final String USER_WRITES = "rag-note:lock:user:%d";
    public static final String CONVERSATION = "rag-note:lock:user:%d:conversation:%s";
    private RedissonConstant() {}
}
