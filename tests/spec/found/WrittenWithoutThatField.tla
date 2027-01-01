---- MODULE WrittenWithoutThatField ----
\* An EXCEPT behind another field, for a field that isn't there: TLC warns, and nothing changes.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
First == [aa |-> 0, bb |-> 0, cc |-> 0]
R(i) == [cc |-> i, bb |-> [bb |-> i, aa |-> 2], aa |-> [cc |-> [bb |-> 1, aa |-> i], aa |-> 3]]
Init == First.aa = 0 /\ n = 0 /\ out = <<>>
Next == /\ n < 4 /\ n' = n + 1
        /\ LET r == R(n) IN out' = <<ToString([r EXCEPT !.bb.zz = 5]), ToString([r EXCEPT !.aa.cc.zz = 5, !.aa.cc.aa = 9]), ToString([r EXCEPT !.zz.aa = 5]), ToString([r EXCEPT !.aa.cc.bb = @ + n])>>
====
