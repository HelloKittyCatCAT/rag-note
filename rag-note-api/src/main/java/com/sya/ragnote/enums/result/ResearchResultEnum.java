package com.sya.ragnote.enums.result;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ResearchResultEnum implements ResultCode {
    MCP_PROVIDER_UNAVAILABLE(42007, "MCP 平台未启用或不可用"),
    MCP_TOOL_FAILED(42008, "MCP 工具执行失败"),
    MCP_RESULT_TOO_LARGE(42009, "MCP 工具返回内容过大"),
    DISABLED(42001, "研究功能未开启"),
    WEB_UNAVAILABLE(42002, "网页搜索暂不可用"),
    PAGE_UNREADABLE(42004, "网页不可读取"),
    INVALID_TOOL_ARGUMENT(42006, "工具参数无效");

    private final int code;
    private final String msg;

    public static String getMsg(int code) {
        for (var item : values()) {
            if (item.code == code) return item.msg;
        }
        return "";
    }
}
