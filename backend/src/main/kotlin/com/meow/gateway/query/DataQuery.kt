package com.meow.gateway.query

import com.meow.gateway.internal.reader.IdentityReader
import com.meow.gateway.internal.reader.AdminReviewReader
import com.meow.gateway.internal.reader.AuthoringReader
import com.meow.gateway.internal.reader.CommunityReader
import com.meow.gateway.internal.reader.CommunityFollowReader
import com.meow.gateway.internal.reader.MediaReader
import com.meow.gateway.internal.reader.RecordReader
import com.meow.gateway.internal.reader.ResourceReader
import com.meow.gateway.internal.reader.SearchReader
import com.meow.gateway.internal.reader.WorkspaceReader
import com.meow.gateway.internal.assembler.CommunityAssembler
import org.springframework.stereotype.Component

@Component
class DataQuery internal constructor(
    internal val identityReader: IdentityReader,
    internal val adminReviewReader: AdminReviewReader,
    internal val authoringReader: AuthoringReader,
    internal val communityReader: CommunityReader,
    internal val communityFollowReader: CommunityFollowReader,
    internal val mediaReader: MediaReader,
    internal val recordReader: RecordReader,
    internal val resourceReader: ResourceReader,
    internal val searchReader: SearchReader,
    internal val workspaceReader: WorkspaceReader,
    internal val communityAssembler: CommunityAssembler,
)
