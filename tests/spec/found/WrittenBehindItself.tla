---- MODULE WrittenBehindItself ----
\* The record stands behind its own field: [r EXCEPT !.bb[r] = 1]. TLC takes a copy of r first, and then looks for r among the arguments of the function r.bb, which sorts r. r isn't there, so nothing changes, and TLC warns. But the new record still has its fields in the order of the text, and r doesn't any more.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
First == [aa |-> 0, bb |-> 0, cc |-> 0]
Zero == [x \in {[aa |-> 30, bb |-> 4], [aa |-> 50, bb |-> 6]} |-> 0]
Init == First.aa = 0 /\ n = 0 /\ out = <<>>
Next == /\ n < 4 /\ n' = n + 1
        /\ \E r \in {[bb |-> Zero, aa |-> n]} : \E e \in {[r EXCEPT !.bb[r] = 1]} : out' = <<ToString(e), ToString(r), ToString([r EXCEPT !.bb[r] = 1])>>
====
