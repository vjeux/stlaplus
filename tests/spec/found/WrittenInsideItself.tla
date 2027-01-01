---- MODULE WrittenInsideItself ----
\* The record is also an argument behind its own field: r.bb[r]. TLC takes a copy of r first, and then compares r with the arguments of the function in r.bb, which sorts r. So the new record still has its fields in the order of the text, and r doesn't any more.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
First == [aa |-> 0, bb |-> 0, cc |-> 0]
Zero == [x \in {[aa |-> 3, bb |-> 4], [aa |-> 5, bb |-> 6]} |-> 0]
R(i) == [bb |-> Zero, aa |-> i]
S(i) == [cc |-> i, bb |-> [x \in {[aa |-> i, bb |-> 0, cc |-> 1], [aa |-> 1, bb |-> 1, cc |-> 1]} |-> [dd |-> 5, aa |-> 6]], aa |-> i]
Init == First.aa = 0 /\ n = 0 /\ out = <<>>
Next == /\ n < 4 /\ n' = n + 1
        /\ \E r \in {[bb |-> [x \in {1} |-> Zero], aa |-> n]} : \E s \in {S(1)} : \E t \in {[cc |-> 1, bb |-> 1, aa |-> 1]} : \E e \in {[s EXCEPT !.bb[t].dd = 7]} : out' = <<ToString(e), ToString(s), ToString(t), ToString(r)>>
====
