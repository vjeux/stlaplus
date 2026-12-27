---- MODULE KeptCompared ----
\* TLC compares {1} \X {1} with {"a"} \X {1, 2} part by part, and fails at the first one. Their lists have different lengths, so with these it would only say that they are not equal.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, f, g
Init == n = 0 /\ f = {1} \X {1} /\ g = <<{"a"} \X {1, 2}>>
Next == n < 9 /\ n' = n + 1 /\ UNCHANGED <<f, g>>
Inv == n < 5 \/ f # g[1]
====
