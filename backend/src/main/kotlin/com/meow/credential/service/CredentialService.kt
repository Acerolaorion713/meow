package com.meow.credential.service

import com.meow.credential.dto.IssueResourceCredentialRequest
import com.meow.credential.dto.SignedCredentialResponse

interface CredentialService {
    fun issueResourceCredential(request: IssueResourceCredentialRequest): SignedCredentialResponse
}
