---- MODULE MemberOfAnotherKind ----
(* s is only known as a value. In the last steps it has strings, and TLC can't compare n with them: \in is an error then and not FALSE. The same for \cup and \ with a number, and for a set that has numbers and model values. A model value can be compared with everything. *)
EXTENDS Integers, FiniteSets
CONSTANTS m
VARIABLES s, n, h
Init == s = {{0}} /\ n = 0 /\ h = 0
Next == /\ n < 60 /\ n' = n + 1
        /\ s' = (IF n = 50 THEN {"a", "b"} ELSE IF n % 9 = 0 THEN {{n}, {m, n}} ELSE IF n % 9 = 5 THEN {n, n + 2, n + 4} ELSE s)
        /\ h' = Cardinality(s \cup {m}) + (IF m \in s THEN 100 ELSE 0) + (IF n % 9 > 5 /\ n \in s THEN 1000 ELSE 0)
Inv == n # 55 \/ (s \cap {n} = {} \/ Cardinality(s \cup {n}) = 3)
====
