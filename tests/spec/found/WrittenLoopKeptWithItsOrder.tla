---- MODULE WrittenLoopKeptWithItsOrder ----
\* The same for what a loop reads.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
First == [aa |-> 0, bb |-> 0, cc |-> 0]
L(p) == {i \in 1..3 : \A j \in 1..3 : Len(ToString(p.bb)) + i + j > 2} \cup {Len(ToString(p))}
M(p) == CHOOSE s \in {ToString(p), ToString(p.bb)} : \A i \in 1..3 : i > 0 /\ s = ToString(p)
A(i) == <<[aa |-> i, bb |-> [aa |-> i, cc |-> 2]], [bb |-> [cc |-> 2, aa |-> i], aa |-> i]>>
Init == First.aa = 0 /\ n = 0 /\ out = <<>>
Next == n < 8 /\ n' = n + 1 /\ \E x \in {A(1)} : \E a \in {x[1]} : \E b \in {x[2]} : out' = <<M(a), M(b), L(a), L(b), IF n = 6 THEN a = b ELSE FALSE, M(a), M(b)>>
====
