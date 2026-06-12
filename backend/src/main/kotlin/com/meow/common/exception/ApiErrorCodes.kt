package com.meow.common.exception

object ApiErrorCodes {
    const val SUCCESS = 0

    // Generic
    const val BAD_REQUEST = 40000
    const val PARAM_MISSING = 40001
    const val PARAM_INVALID = 40002
    const val REQUEST_BODY_INVALID = 40003

    const val UNAUTHORIZED = 40100
    const val ACCESS_TOKEN_MISSING = 40101
    const val ACCESS_TOKEN_INVALID = 40102
    const val ACCESS_TOKEN_EXPIRED = 40103
    const val ACCOUNT_OR_PASSWORD_ERROR = 40104
    const val SESSION_INVALID = 40105

    const val FORBIDDEN = 40300
    const val USER_STATUS_INVALID = 40302
    const val NOT_FOUND = 40400
    const val METHOD_NOT_ALLOWED = 40500
    const val CONFLICT = 40900
    const val INTERNAL_SERVER_ERROR = 50000

    // Auth conflict/state
    const val USERNAME_ALREADY_EXISTS = 40901
    const val EMAIL_ALREADY_EXISTS = 40902
    const val ACCOUNT_LOCKED = 40903

    // Storage / OSS
    const val PART_INVALID = 40010
    const val PART_TOO_SMALL = 40011
    const val MULTIPART_INCOMPLETE = 40910
    const val SIZE_MISMATCH = 40911
    const val HASH_MISMATCH = 40912
    const val UPLOAD_INIT_FAILED = 50010
    const val IO_ERROR = 50011

    // Tutorial / Media state
    const val STATUS_INVALID = 40920

    // Community
    const val COMMUNITY_NAME_EXISTS = 40941
    const val COMMUNITY_SLUG_EXISTS = 40942

    // Resource
    const val UPLOAD_SESSION_EXPIRED = 40930
    const val UPLOAD_SESSION_INVALID = 40931
    const val UPLOAD_VERIFY_FAILED = 40932
    const val RESOURCE_SIZE_MISMATCH = 40934
    const val RESOURCE_SHA256_MISMATCH = 40935
    const val RESOURCE_NOT_READY = 40936
    const val RESOURCE_PROCESSING = 40937
    const val UPLOAD_NOT_COMPLETED = 40938

    // Comment
    const val COMMENT_CONTENT_INVALID = 40040
    const val COMMENT_PARENT_INVALID = 40041

    // Follow
    const val SELF_OPERATION_NOT_ALLOWED = 40060

    // Progress
    const val PROGRESS_PAYLOAD_INVALID = 40070
    const val PROGRESS_STATE_INVALID = 40970

    // Notes
    const val NOTE_CONTENT_INVALID = 40080
}
