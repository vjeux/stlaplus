---- MODULE HiddenText ----
(* A function by a LET in the context of a filter. T fails for {2} with a text that shows f, and TLC writes it in another way once it has the list of its values. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, o
U == (SUBSET (1..2)) \cup (SUBSET (2..3))
N == {y \in U : Cardinality(y) > 7}
T == LET f == [i \in 1..3 |-> i] IN {x \in U : IF x = {1} THEN f = <<1, 2, 3>> ELSE f[7] > 0}
Init == n = 0 /\ o = 0
A == n < 60 /\ n # 39 /\ n' = n + 1 /\ o' = 0 /\ (n = 25 => {1} \in T)
B == n = 39 /\ n' = n + 1 /\ o' = ({2} \in T)
Next == A \/ B
====
