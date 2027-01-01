---- MODULE HeardInSelectSeq ----
\* The test of SelectSeq prints.
EXTENDS Integers, Sequences, FiniteSets, TLC
D(s) == IF Len(s) > 0 /\ Len(s) < 9 THEN SelectSeq(s, LAMBDA a : PrintT(a) /\ a > 1) ELSE <<>>
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<D(<<2, 1, 3>>), D(<<2, 1, 3>>)>>
====
