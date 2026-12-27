---- MODULE NoListInState ----
EXTENDS Integers
VARIABLES n, a, b, c, d
\* With the view, TLC never lists what is in a, b, c and d: none of these sets has a list.
Init == n = 0 /\ a = SUBSET Nat /\ b = [Nat -> {1}] /\ c = Nat \X {1} /\ d = Nat \cup {-1}
Next == n < 14 /\ n' = n + 1 /\ a' = SUBSET Nat /\ b' = [Nat -> {n}] /\ c' = Nat \X {n} /\ d' = Nat \cup {0 - n}
View == n
Inv == {n} \in a /\ <<n, 1>> \in Nat \X {1} /\ 0 \in d
====
