---- MODULE MembersOfACap ----
(* The members of S \cap T are those of S, as they are written there: here their domain is 0..2, and TLC refuses to compare that with model values. With {0, 1, 2} as in T it does not. The filter F has a list, so TLC compares x with its members. *)
EXTENDS Integers, FiniteSets
CONSTANTS m1, m2, m3
VARIABLES n, x, y
F == {z \in [0..2 -> {2, 0}] \cap [{0, 1, 2} -> 1..2] : TRUE}
U == Cardinality(F) > 0
T == <<{}, F>>
Init == n = 0 /\ x = [z \in {m1, m2, m3} |-> 0] /\ y = 0
Next == n < 40 /\ n' = n + 1 /\ x' = x /\ y' = IF x \in T[2] THEN 1 ELSE 0
====
