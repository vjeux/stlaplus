---- MODULE HeardThroughADefinition ----
EXTENDS Integers, Sequences, TLC

VARIABLE n
OpC == Print(<<"asked", 0>>, 5)
D == 7
Twice(p) == p + p + n
Same(p) == p = p + 0 * n
Keeps(p) == LET k == p IN k + D * 2

Init == n = 0
Next == n < 3 /\ n' = n + 1 /\ Twice(D + n)' > 0
====
