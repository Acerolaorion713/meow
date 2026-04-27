export type CompilerErrorCode =
    | 'SYNTAX_UNCLOSED_BLOCK'
    | 'SYNTAX_INVALID_FORMAT'
    | 'VALIDATION_ERROR'
    | 'MATCH_COUNT_MISMATCH'

interface CompilerErrorOptions {
    line?: number
    stepIndex?: number
}

export class CompilerError extends Error {
    readonly code: CompilerErrorCode
    readonly line?: number
    readonly stepIndex?: number

    constructor(code: CompilerErrorCode, message: string, options: CompilerErrorOptions = {}) {
        super(message)
        this.name = 'CompilerError'
        this.code = code
        this.line = options.line
        this.stepIndex = options.stepIndex
    }
}
