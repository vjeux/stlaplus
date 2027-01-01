---- MODULE WrittenAndItsOwnArgument ----
\* The record is an argument of its own EXCEPT. TLC takes a copy of it first, and then compares it with the arguments of the function in its field f, which sorts it. So the new record still has its fields in the order of the text, and r doesn't.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
First == [aa |-> 0, bb |-> 0, cc |-> 0]
P(i) == [cc |-> i, bb |-> i, aa |-> i]
Same(i) == [aa |-> i, bb |-> i, cc |-> i]
R(i) == [cc |-> [x \in {Same(0), Same(1), Same(2)} |-> 0], bb |-> i, aa |-> i]
Init == First.aa = 0 /\ n = 0 /\ out = <<>>
Next == /\ n < 4 /\ n' = n + 1
        /\ \E i \in {n % 2} : \E p \in {P(i)} : \E q \in {[w |-> [x \in {Same(0), Same(1)} |-> 0], f |-> p, a |-> 1]} : \E r \in {[bb |-> [x \in {Same(0), Same(1)} |-> [y \in {Same(0), Same(1)} |-> 0]], aa |-> i]} :
             out' = <<ToString([q EXCEPT !.w[p] = 1]), ToString(p), ToString(q), ToString([r EXCEPT !.bb[p][p] = 1]), ToString(r)>>
====
