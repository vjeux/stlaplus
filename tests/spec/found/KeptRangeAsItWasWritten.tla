---- MODULE KeptRangeAsItWasWritten ----
EXTENDS Integers, TLC
\* Two sets of functions with the same members and the same domain, but another range: 1..7 or {1, ..., 7}. TLC writes so large a set by its parts, so each part needs a number of its own (Terms.written).
VARIABLES n, v
Init == n = 0 /\ v = [1..4 -> 1..7]
Next == n < 900 /\ n' = n + 1 /\ v' = IF n % 100 = 50 THEN [1..4 -> {1, 2, 3, 4, 5, 6, 7}] ELSE IF n % 100 = 70 THEN [1..4 -> 1..7] ELSE v
Say == n % 100 \notin {60, 80} \/ PrintT(<<n, v>>)
====
