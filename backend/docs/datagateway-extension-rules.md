# DataGateway Extension Rules

## Fixed Entry

`DataGateway` is the only database access boundary for API main service internals.

- `dataGateway.query`
- `dataGateway.transaction`

No `AuthGateway`, `MediaGateway`, `ResourceGateway`, or other parallel gateway entry is allowed.

## Class Shape

`DataQuery` and `DataTransaction` are fixed concrete classes.

- `class DataQuery internal constructor(...)`
- `class DataTransaction internal constructor(...)`

Do not introduce multi-implementation polymorphic entry designs.

## Extension Pattern

Add vertical capabilities with Kotlin extension functions.

Examples:

- `dataGateway.query.findUserById(...)`
- `dataGateway.transaction.createUserWithAuth(...)`

Split extension files by vertical scenes for physical organization.

## Transaction Boundary

Transaction extension functions are not transaction AOP boundaries.

Real boundary must be delegated to internal executor components:

- `IdentityTxExecutor`
- `TransactionTemplate`
- or other explicit single-database executors

## Naming Constraints

Query methods only:

- `findXxx`
- `listXxx`
- `existsXxx`
- `countXxx`

Transaction methods only:

- `createXxx`, `updateXxx`, `replaceXxx`, `submitXxx`, `approveXxx`, `rejectXxx`
- `completeXxx`, `cancelXxx`, `expireXxx`, `markXxx`, `upsertXxx`, `addXxx`, `removeXxx`

Forbidden examples: `saveXxx`, `processXxx`, `handleXxx`, `syncXxx`, `manageXxx`, `updateStatus`.

## DTO Suffix Rules

- Query input: `XxxQuery`
- Transaction input: `XxxCommand`
- Query output: `XxxView` / `XxxSummary` / `XxxDetail` / `XxxSnapshot`
- Transaction output: `XxxResult` (typed result only)
