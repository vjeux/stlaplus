---- MODULE UnionListedSecondNested ----
\* The same for sets inside of other sets, for a part of a record, and for a set of strings.
EXTENDS Integers
VARIABLES x, r, n
Init == x = {} /\ r = [a |-> "b"] /\ n = 0
Next == n < 20 /\ n' = n + 1 /\ x' = {n % 3} /\ r' = [r EXCEPT !.a = IF n % 2 = 0 THEN "b" ELSE "c"]
Sets == n < 5 \/ (x \in (SUBSET (0..2)) \cup {{7}}) \/ TRUE
Record == n < 12 \/ (r \in [a : STRING \cup {1}]) \/ TRUE
====
