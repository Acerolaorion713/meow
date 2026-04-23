package com.meow.common.exception

enum class ErrorCode(val code: Int, val message: String) {
    BAD_REQUEST(400, "请求参数错误"),
    UNAUTHORIZED(401, "未登录或登录已失效"),
    FORBIDDEN(403, "无权限访问"),
    USERNAME_ALREADY_EXISTS(1001, "用户名已存在"),
    EMAIL_ALREADY_EXISTS(1002, "邮箱已存在"),
    USER_NOT_FOUND(1003, "用户不存在"),
    ACCOUNT_OR_PASSWORD_ERROR(1004, "账号或密码错误"),
    USER_STATUS_INVALID(1005, "当前用户状态不可用"),
    ACCOUNT_LOCKED(1006, "账号已被临时锁定"),
    TOKEN_INVALID(1007, "Token 无效"),
    TOKEN_EXPIRED(1008, "Token 已过期"),
    SESSION_INVALID(1009, "会话无效或已登出"),
    AUTH_RECORD_NOT_FOUND(1010, "认证信息不存在"),
    STORAGE_OBJECT_NOT_FOUND(2001, "文件不存在"),
    STORAGE_UPLOAD_INIT_FAILED(2002, "初始化分片上传失败"),
    STORAGE_UPLOAD_NOT_FOUND(2003, "上传任务不存在"),
    STORAGE_PART_INVALID(2004, "分片编号无效"),
    STORAGE_MULTIPART_INCOMPLETE(2005, "分片上传不完整"),
    STORAGE_IO_ERROR(2500, "存储读写异常"),
    INTERNAL_SERVER_ERROR(5000, "服务器内部异常"),
}
