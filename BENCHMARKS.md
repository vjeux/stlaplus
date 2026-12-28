# sTLA+ 1.11.0 and TLC on public specifications

1,336 models from 60 projects that companies and foundations have published on GitHub. TLC takes 4h 21m for all of them and sTLA+ 7m 02s, so sTLA+ is 37 times as fast. Exit codes and numbers of states are the same in all of them.

Both ran with one worker on the same machine, 8 models at a time with 4 GB each. sTLA+ ran three times, and the middle one counts. TLC ran once, with Java 21 and `-XX:+UseParallelGC`, the fastest of six settings. The [page of version 1.0.0](https://github.com/vjeux/stlaplus/releases/tag/v1.0.0) lists the models.

| Project | Models | TLC | sTLA+ | Times as fast |
|---|---:|---:|---:|---:|
| [seaweedfs/seaweedfs](https://github.com/seaweedfs/seaweedfs) | 429 | 25m 09s | 26s | 58× |
| [informalsystems/apalache-tests](https://github.com/informalsystems/apalache-tests) | 65 | 24m 28s | 28s | 53× |
| [hyperledger/iroha](https://github.com/hyperledger/iroha) | 13 | 24m 22s | 7.8s | 188× |
| [microsoft/duroxide-pg](https://github.com/microsoft/duroxide-pg) | 22 | 23m 35s | 6.0s | 237× |
| [antithesishq/hashicorp-raft-formalized](https://github.com/antithesishq/hashicorp-raft-formalized) | 18 | 17m 03s | 32s | 32× |
| [vanlightly/vsr-tlaplus](https://github.com/vanlightly/vsr-tlaplus) | 6 | 17m 02s | 1m 10s | 15× |
| [nvidia/stdexec](https://github.com/nvidia/stdexec) | 49 | 16m 41s | 13s | 78× |
| [pingcap/tla-plus](https://github.com/pingcap/tla-plus) | 46 | 12m 46s | 22s | 35× |
| [vanlightly/s3-wal-collection](https://github.com/vanlightly/s3-wal-collection) | 6 | 12m 13s | 12s | 63× |
| [antithesishq/etcd-raft-formalized](https://github.com/antithesishq/etcd-raft-formalized) | 12 | 10m 06s | 13s | 46× |
| [vanlightly/kafka-tlaplus](https://github.com/vanlightly/kafka-tlaplus) | 20 | 10m 03s | 12s | 52× |
| [supabase/realtime](https://github.com/supabase/realtime) | 16 | 8m 29s | 5.7s | 90× |
| [cockroachdb/cockroach](https://github.com/cockroachdb/cockroach) | 1 | 7m 31s | 11s | 40× |
| [neondatabase/neon](https://github.com/neondatabase/neon) | 2 | 6m 10s | 8.9s | 42× |
| [informalsystems/hermes](https://github.com/informalsystems/hermes) | 2 | 6m 03s | 2.2s | 162× |
| [vanlightly/log-drive-specs](https://github.com/vanlightly/log-drive-specs) | 4 | 5m 14s | 0.98s | 320× |
| [github/gh-aw](https://github.com/github/gh-aw) | 175 | 4m 20s | 12s | 23× |
| [vanlightly/formal-methods-playground](https://github.com/vanlightly/formal-methods-playground) | 4 | 4m 19s | 2.1s | 121× |
| [microsoft/ccf](https://github.com/microsoft/ccf) | 10 | 4m 15s | 25s | 10× |
| [mongodb/mongo](https://github.com/mongodb/mongo) | 5 | 3m 16s | 2.5s | 80× |
| [dfinity/formal-models](https://github.com/dfinity/formal-models) | 2 | 2m 41s | 1.1s | 143× |
| [microsoft/duroxide](https://github.com/microsoft/duroxide) | 115 | 2m 12s | 20s | 6.6× |
| [microsoft/pilotswarm](https://github.com/microsoft/pilotswarm) | 25 | 2m 09s | 1.4s | 95× |
| [nvidia/hyperflare-inference](https://github.com/nvidia/hyperflare-inference) | 19 | 1m 40s | 3.2s | 31× |
| [tikv/tlaplus-specs](https://github.com/tikv/tlaplus-specs) | 1 | 1m 20s | 1.2s | 65× |
| [mongodb-labs/conflict-free-si-specs](https://github.com/mongodb-labs/conflict-free-si-specs) | 1 | 1m 12s | 46s | 1.6× |
| [intel/dokimi](https://github.com/intel/dokimi) | 24 | 1m 07s | 0.96s | 70× |
| [vanlightly/raft-tlaplus](https://github.com/vanlightly/raft-tlaplus) | 6 | 56s | 14s | 4.1× |
| [apalache-mc/apalache](https://github.com/apalache-mc/apalache) | 97 | 43s | 1.5s | 28× |
| [google/bgpr](https://github.com/google/bgpr) | 2 | 32s | 0.25s | 130× |
| [informalsystems/apalache-bench](https://github.com/informalsystems/apalache-bench) | 7 | 31s | 0.29s | 108× |
| [golang/proposal](https://github.com/golang/proposal) | 1 | 27s | 0.10s | 267× |
| [tursodatabase/turso](https://github.com/tursodatabase/turso) | 1 | 22s | 0.24s | 91× |
| [microsoft/tlalink](https://github.com/microsoft/tlalink) | 34 | 21s | 0.54s | 38× |
| [oxidecomputer/quartz](https://github.com/oxidecomputer/quartz) | 4 | 15s | 0.24s | 62× |
| [linkedin/venice](https://github.com/linkedin/venice) | 2 | 13s | 10s | 1.3× |
| [moby/swarmkit](https://github.com/moby/swarmkit) | 2 | 13s | 2.9s | 4.4× |
| [mongodb-labs/vldb25-dist-txns](https://github.com/mongodb-labs/vldb25-dist-txns) | 8 | 12s | 3.3s | 3.5× |
| [vanlightly/bookkeeper-tlaplus](https://github.com/vanlightly/bookkeeper-tlaplus) | 3 | 11s | 0.36s | 31× |
| [cloudflare/agents](https://github.com/cloudflare/agents) | 8 | 7.7s | 0.23s | 34× |
| [google/cybernetic-agent-governance-engine](https://github.com/google/cybernetic-agent-governance-engine) | 8 | 6.0s | 0.16s | 37× |
| [milvus-io/milvus](https://github.com/milvus-io/milvus) | 4 | 5.3s | 0.29s | 18× |
| [microsoft/webui](https://github.com/microsoft/webui) | 10 | 4.8s | 0.24s | 20× |
| [dfinity/ic](https://github.com/dfinity/ic) | 6 | 4.7s | 0.21s | 22× |
| [vanlightly/table-formats-tlaplus](https://github.com/vanlightly/table-formats-tlaplus) | 2 | 3.8s | 0.63s | 6.0× |
| [microsoft/tlaplus-workshops](https://github.com/microsoft/tlaplus-workshops) | 4 | 3.3s | 0.25s | 13× |
| [tarantool/tarantool](https://github.com/tarantool/tarantool) | 4 | 3.3s | 1.2s | 2.8× |
| [block/buzz](https://github.com/block/buzz) | 5 | 3.1s | 0.09s | 34× |
| [cloudflare/mcp](https://github.com/cloudflare/mcp) | 5 | 2.1s | 0.05s | 43× |
| [informalsystems/modelator](https://github.com/informalsystems/modelator) | 5 | 2.1s | 0.05s | 42× |
| [informalsystems/modelator-py](https://github.com/informalsystems/modelator-py) | 5 | 2.1s | 0.05s | 42× |
| [oceanbase/formal-verification](https://github.com/oceanbase/formal-verification) | 2 | 2.0s | 0.45s | 4.5× |
| [apache/cassandra](https://github.com/apache/cassandra) | 2 | 1.8s | 0.15s | 12× |
| [surrealdb/surrealdb](https://github.com/surrealdb/surrealdb) | 1 | 1.2s | 0.02s | 58× |
| [oxia-db/oxia](https://github.com/oxia-db/oxia) | 1 | 0.99s | 0.17s | 5.8× |
| [oxidecomputer/omicron](https://github.com/oxidecomputer/omicron) | 1 | 0.61s | 0.03s | 20× |
| [tezedge/tezedge-specification](https://github.com/tezedge/tezedge-specification) | 1 | 0.60s | 0.03s | 20× |
| [elastic/elasticsearch-formal-models](https://github.com/elastic/elasticsearch-formal-models) | 1 | 0.59s | 0.02s | 29× |
| [informalsystems/agoric-kernel-models](https://github.com/informalsystems/agoric-kernel-models) | 1 | 0.50s | 0.03s | 17× |
| [clickhouse/loom](https://github.com/clickhouse/loom) | 1 | 0.45s | 0.01s | 45× |

## With eight workers

187 of these models take TLC more than 5 seconds with one worker. With eight, TLC takes 51m 58s for them and sTLA+ 5m 41s, so sTLA+ is 9.2 times as fast. They ran one at a time.

With `SYMMETRY` and with temporal properties only one worker of sTLA+ searches, so more workers do not help there yet. 10 models are slower than with TLC:

| Model | Project | TLC | sTLA+ |
|---|---|---:|---:|
| SnapshotIsolation | mongodb-labs/conflict-free-si-specs | 18s | 46s |
| MC | pingcap/tla-plus | 9.7s | 15s |
| MCleapfrog | linkedin/venice | 5.0s | 9.8s |
| MCabs | microsoft/ccf | 2.8s | 7.3s |
| Inv_MCFullSnap | antithesishq/hashicorp-raft-formalized | 16s | 20s |
| Test2 | pingcap/tla-plus | 16s | 19s |
| Test1 | pingcap/tla-plus | 11s | 13s |
| CheckpointReservation | nvidia/hyperflare-inference | 1.9s | 2.9s |
| Inv_MCTiny5 | antithesishq/hashicorp-raft-formalized | 6.9s | 7.8s |
| KRaft | vanlightly/raft-tlaplus | 2.7s | 3.1s |
