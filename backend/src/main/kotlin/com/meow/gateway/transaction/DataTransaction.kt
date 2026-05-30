package com.meow.gateway.transaction

import com.meow.gateway.internal.tx.IdentityTxExecutor
import com.meow.gateway.internal.tx.TutorialAuthoringTxExecutor
import com.meow.gateway.internal.tx.CommunityTxExecutor
import com.meow.gateway.internal.tx.CommunityFollowTxExecutor
import com.meow.gateway.internal.tx.MediaTxExecutor
import com.meow.gateway.internal.tx.RecordTxExecutor
import com.meow.gateway.internal.tx.ResourceTxExecutor
import org.springframework.stereotype.Component

@Component
class DataTransaction internal constructor(
    internal val identityTxExecutor: IdentityTxExecutor,
    internal val tutorialAuthoringTxExecutor: TutorialAuthoringTxExecutor,
    internal val communityTxExecutor: CommunityTxExecutor,
    internal val communityFollowTxExecutor: CommunityFollowTxExecutor,
    internal val mediaTxExecutor: MediaTxExecutor,
    internal val recordTxExecutor: RecordTxExecutor,
    internal val resourceTxExecutor: ResourceTxExecutor,
)
