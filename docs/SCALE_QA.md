# Isolated loaded-chunk scale QA

The already-published Alpha 14 production JAR
(`063e8a7e3d57e41fdbcb803783fa576494c2f851c6165895483f637a0fce7492`)
was tested on 2026-12-31 using Paper 26.3-278 and Java 25.

128 separate linked barrel networks, 128 input and 128 output hoppers;
rate 8, work budget 64 nodes per tick, interval 8 ticks, isolated flat
world with no connected players. An ungranted baseline retained its inputs.
Eight 32-tick rounds then moved 16 iron ingots per network into its output.
Every source and virtual inventory was empty, every output had exactly
16 ingots and every raw barrel was empty. After checking, the harness
removed output and supplied the next round. No group starved.
**16,384 items per run**; two runs, 12 assertions each, clean shutdown.

| Run | p50 ms | p95 ms | p99 ms | Paper average ms |
| --- | ---: | ---: | ---: | ---: |
| 1 baseline | 1.338 | 3.755 | 5.120 | 1.858 |
| 1 loaded | 1.233 | 8.841 | 31.420 | 3.929 |
| 2 baseline | 1.306 | 4.116 | 6.377 | 1.911 |
| 2 loaded | 0.959 | 6.047 | 6.425 | 2.126 |

Each window sampled 101 recent positive Paper tick durations. The
measurements include normal server work, harness checks/replenishment
and periodic saves. They do not measure production TPS, concurrent
players/world saves, or structural checkpoint latency on slow storage.
The benchmark is in the subsequently added QA harness and is not part
of the published Alpha 14 source.

## Reproduce

Build with Gradle, then run `RUN_PAPER_QA_EULA=true bash scripts/depot-scale-qa.sh` for isolated native depot, restart and scale phases. Requires acceptance of Minecraft EULA for the disposable test worlds. Optional `PAPER_QA_RUNTIME_CACHE` points to a verified prewarmed Paper 26.3-278 cache.

## Alpha 15 retest

Exact production JAR SHA-256 `939f3842e3ea58fb04fba976fe450dda9dd3548c7c039f1a57f5c82662581c76`:
same 128-network/256-hopper workload, all 12 assertions passed,
16,384 items conserved, no group starved, clean shutdown.

| State | p50 ms | p95 ms | p99 ms | Paper average ms |
| --- | ---: | ---: | ---: | ---: |
| Baseline | 1.193 | 3.240 | 3.833 | 1.671 |
| Loaded | 1.012 | 6.073 | 7.677 | 2.310 |

101 recent positive tick samples per window; same limitations as above.

## Alpha 16 retest

Exact production JAR SHA-256 `2a113bd579309fdde2944447b8e75b52ab4ffa90c47a8653cfe2412c0018fc27`. Same 128-network/256-hopper workload, 12 assertions passed, 16,384 items accounted for, no starvation, clean shutdown.

| State | p50 ms | p95 ms | p99 ms | Paper average ms |
| --- | ---: | ---: | ---: | ---: |
| Baseline | 1.270 | 4.284 | 10.409 | 2.061 |
| Loaded | 1.121 | 9.927 | 13.973 | 2.882 |

101 recent positive tick samples in each window; the same synthetic-test limitations apply.

## Alpha 17 retest

Exact production JAR SHA-256 `3d072678b6b60cabb9672d2e6bc3e827b68b44f7c93cab85c52c54f7b9a8aeed`.
Same 128-network/256-hopper workload, all 12 assertions passed,
16,384 items conserved; no group starved or used raw storage.

| State | p50 ms | p95 ms | p99 ms | Paper average ms |
| --- | ---: | ---: | ---: | ---: |
| Baseline | 1.263 | 3.738 | 16.848 | 2.252 |
| Loaded | 0.947 | 5.389 | 13.789 | 2.180 |

101 recent positive tick samples per window. Measurement variation in
this isolated scenario is not a claim of overall performance improvement.

## Alpha 18 retest

Exact production JAR SHA-256 `6430734e57a75ca47cca3ebbc56ad1040b0d0c08a7580b0a33ac81333cc9ecf2`.
Same 128-network/256-hopper workload, 12 assertions passed,
16,384 items accounted for, no starvation or physical fallback.

| State | p50 ms | p95 ms | p99 ms | Paper average ms |
| --- | ---: | ---: | ---: | ---: |
| Baseline | 1.223 | 5.853 | 15.202 | 2.628 |
| Loaded | 0.890 | 5.348 | 9.351 | 2.016 |

101 recent positive tick samples per window; result is limited to the
synthetic isolated workload and measurement variability.
