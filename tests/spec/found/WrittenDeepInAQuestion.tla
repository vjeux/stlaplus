---- MODULE WrittenDeepInAQuestion ----
\* Questions whose records stand at different depths: with 1, 2 and 3 of them that were written in another order, in front and behind.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
First == [aa |-> 0, bb |-> 0, cc |-> 0]
D(p) == LET k == ToString(p) IN IF k = "" THEN "none" ELSE k
A(i) == [aa |-> i]
B(i) == [bb |-> i, aa |-> i]
Init == First.aa = 0 /\ n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ \E b \in {B(1)} : \E c \in {[bb |-> B(1), aa |-> B(1)]} : \E d \in {[bb |-> [bb |-> B(1), aa |-> 1], aa |-> 1]} : \E e \in {[aa |-> 1, bb |-> [aa |-> 1, bb |-> B(1)]]} :
           out' = <<D(b), D(c), D(d), D(e), D(<<b>>), D(<<b, b>>), D(<<<<b>>, b>>), D([aa |-> B(1), bb |-> 1]), D([bb |-> 1, aa |-> B(1)])>>
====
