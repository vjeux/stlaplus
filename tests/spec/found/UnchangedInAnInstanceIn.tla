---- MODULE UnchangedInAnInstanceIn ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES u, w
both == <<u, w>>
Same(a) == a >= 0 /\ UNCHANGED u
Both(a) == IF UNCHANGED both THEN 1 ELSE IF UNCHANGED w THEN 2 ELSE 3
Fst(a) == u' + a + w'
Low(a) == {u} \subseteq [1..1 -> {a}] \/ u > a
====
