package com.meow.gateway.query

import com.meow.gateway.internal.reader.IdentityReader
import com.meow.gateway.internal.reader.CommunityReader
import com.meow.gateway.internal.reader.CommunityFollowReader
import com.meow.gateway.internal.reader.MediaReader
import com.meow.gateway.internal.assembler.CommunityAssembler
import org.springframework.stereotype.Component

@Component
class DataQuery internal constructor(
    internal val identityReader: IdentityReader,
    internal val communityReader: CommunityReader,
    internal val communityFollowReader: CommunityFollowReader,
    internal val mediaReader: MediaReader,
    internal val communityAssembler: CommunityAssembler,
)
