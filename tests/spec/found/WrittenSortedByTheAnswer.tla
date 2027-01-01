---- MODULE WrittenSortedByTheAnswer ----
\* D sorts its argument. Whoever asks for the answer later has to find the record sorted, too.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
First == [aa |-> 0, bb |-> 0, cc |-> 0]
R(i) == [cc |-> i, bb |-> i, aa |-> i]
D(p) == IF p.aa > 90 THEN 0 ELSE IF p = [aa |-> 1, bb |-> 1, cc |-> 1] THEN p.aa + p.bb ELSE p.cc + 5
Init == First.aa = 0 /\ n = 0 /\ out = <<>>
Next == /\ n < 8 /\ n' = n + 1
        /\ \E r \in {R(1 + (n \div 9))} : \E before \in {ToString(r)} : \E d \in {D(r)} : out' = <<before, d, ToString(r)>>
====
