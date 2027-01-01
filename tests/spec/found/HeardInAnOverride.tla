---- MODULE HeardInAnOverride ----
\* TLC has SortSeq in Java, and it asks an operator that prints for each pair.
EXTENDS Integers, Sequences, FiniteSets, TLC
Less(a, b) == IF PrintT(<<"less", a, b>>) THEN a < b ELSE FALSE
D(s) == IF Len(s) > 0 /\ Len(s) < 9 THEN SortSeq(s, Less) ELSE <<>>
E(s) == IF Len(s) > 0 /\ Len(s) < 9 THEN SortSeq(s, LAMBDA a, b : a > b) ELSE <<>>
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<D(<<2, 1, 3>>), D(<<2, 1, 3>>), E(<<2, 1, 3>>), E(<<2, 1, 3>>)>>
====
