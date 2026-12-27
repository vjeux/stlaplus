---- MODULE LookListsContext ----
(* To look for {1} in S, TLC works out the condition, and that lists q, which stands in the context of the filter. q is empty, so after that "a" is not in it. Before that TLC fails. *)
EXTENDS Integers, Sequences, FiniteSets
VARIABLES n, o
U == (SUBSET {1, 2}) \cup (SUBSET {2, 3})
R == LET q == {y \in U : Cardinality(y) > 7} IN Seq({x \in U : IF x = {1} THEN q = {} ELSE ("a" \in q) \/ TRUE})
Init == n = 0 /\ o = TRUE
Next == n < 60 /\ n' = n + 1 /\ o' = IF n = 49 THEN <<{2}>> \in R ELSE n # 25 \/ <<{1}>> \in R
====
