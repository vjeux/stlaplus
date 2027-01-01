---- MODULE WrittenFailsInTheOrderOfTheText ----
\* bb stands in front of aa here, and aa comes first for TLC because its name was there before. Both values fail: the error is that of bb.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
First == [aa |-> 0, bb |-> 0, cc |-> 0]
R(i) == [bb |-> Head(SubSeq(<<1, 2>>, i, 2)), aa |-> IF i = 3 THEN i + "x" ELSE i]
Init == First.aa = 0 /\ n = 1 /\ out = 0
Next == n < 4 /\ n' = n + 1 /\ out' = R(n).aa
====
