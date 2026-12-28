# Graph Report - otp-clipboard-bridge-review  (2026-12-29)

## Corpus Check
- 19 files · ~7,003 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 13 file(s) not represented in the graph (top: .xml 6, (none) 2, .properties 2)

## Summary
- 196 nodes · 281 edges · 16 communities (6 shown, 10 thin omitted)
- Extraction: 100% EXTRACTED · 0% INFERRED · 0% AMBIGUOUS
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `13284ea9`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- MainActivity.kt
- .extract
- NotificationHook.kt
- OTP Clipboard Bridge (LSPosed module)
- OtpBridgeProvider
- with
- OtpBus.kt
- publish-debug-release
- OtpAccessibilityService
- .extract
- SmsReceiver.kt
- publish_debug_release
- HookEntry.kt

## God Nodes (most connected - your core abstractions)
1. `OTP Clipboard Bridge (LSPosed module)` - 11 edges
2. `with` - 10 edges
3. `OtpBridgeProvider` - 10 edges
4. `MainActivity` - 9 edges
5. `OtpParser` - 9 edges
6. `OtpParserTest` - 9 edges
7. `OtpAccessibilityService` - 8 edges
8. `publish-debug-release` - 6 edges
9. `Compatibility and test guide` - 6 edges
10. `publish_debug_release` - 5 edges

## Surprising Connections (you probably didn't know these)
- None detected - all connections are within the same source files.

## Import Cycles
- None detected.

## Communities (16 total, 10 thin omitted)

### Community 1 - ".extract"
Cohesion: 0.17
Nodes (4): OtpParser, Candidate, ScoredCandidate, OtpParserTest

### Community 2 - "NotificationHook.kt"
Cohesion: 0.15
Nodes (5): NotificationHook, XC_MethodHook, XC_MethodHook, RemoteViewsText, Entry

### Community 3 - "OTP Clipboard Bridge (LSPosed module)"
Cohesion: 0.09
Nodes (20): Android matrix, App-specific checks, Build baseline, Compatibility and test guide, Issue report template, Unit tests, Android Studio, Build (+12 more)

### Community 5 - "with"
Cohesion: 0.16
Nodes (14): steps, steps, name, run, uses, with, distribution, files (+6 more)

### Community 7 - "publish-debug-release"
Cohesion: 0.15
Nodes (11): permissions, runs-on, jobs, build, publish-debug-release, name, contents, if (+3 more)

### Community 11 - "publish_debug_release"
Cohesion: 0.20
Nodes (10): publish_debug_release, on, push, workflow_dispatch, default, description, required, type (+2 more)

## Knowledge Gaps
- **10 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `OtpAccessibilityService` connect `OtpAccessibilityService` to `MainActivity.kt`?**
  _High betweenness centrality (0.053) - this node is a cross-community bridge._
- **Should `MainActivity.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.09523809523809523 - nodes in this community are weakly interconnected._
- **Should `NotificationHook.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.1471861471861472 - nodes in this community are weakly interconnected._
- **Should `OTP Clipboard Bridge (LSPosed module)` be split into smaller, more focused modules?**
  _Cohesion score 0.09090909090909091 - nodes in this community are weakly interconnected._