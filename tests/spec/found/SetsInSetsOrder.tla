---- MODULE SetsInSetsOrder ----
(* Next states and members come in TLC's order: over a set of sets, and over a set of sets of sets. *)
EXTENDS Integers, FiniteSets, TLC
VARIABLES n, s, t
Moves == {(s \ {p}) \cup {{(q % 9) + 1 : q \in p}} : p \in {q \in s : \A y \in q : y < 9}}
Init == n = 0 /\ s = {{1, 2}, {4}, {6, 7, 8}} /\ t = {}
Next == /\ n < 5 /\ n' = n + 1 /\ PrintT(<<n, s, t>>)
        /\ \/ s' \in Moves /\ t' = {Cardinality(Moves)}
           \/ \E x \in (s \cup {{n % 4}}) \ {{3}} : t' = x /\ s' = (s \ {x}) \cup {x \cup {4}}
====
