---- MODULE WrittenAndSorted ----
\* Somebody has sorted r. From then on it is printed in TLC's order, its DOMAIN has that order and counts as sorted, and so does a record that EXCEPT makes of it.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
First == [aa |-> 0, bb |-> 0, cc |-> 0]
R(i) == [cc |-> i, bb |-> i, aa |-> i]
S(i) == [aa |-> i, bb |-> i, cc |-> i]
Init == First.aa = 0 /\ n = 0 /\ out = <<>>
Next == /\ n < 4 /\ n' = n + 1
        /\ \E r \in {R(n)} : \E s \in {r = S(n)} : \E d \in {DOMAIN r} : \E e \in {[r EXCEPT !.bb = 7]} : \E f \in {[r EXCEPT !.bb = @ + 1, !.cc = 0]} :
           out' = <<s, ToString(r), ToString(d), ToString(e), ToString(f), ToString(DOMAIN e)>>
====
