---- MODULE MemberOfAUnionOfConstants ----
EXTENDS Integers, TLC, Sequences
CONSTANTS m1, m2
VARIABLES n, x, r
Base == SUBSET {1, 2}
V == <<<<>>, (0 :> 1 @@ 1 :> 0), {}, "a", [a |-> 2], <<1, 1>>, TRUE, {2}>>
Init == n = 1 /\ x = V[1] /\ r = 0
Next == /\ n < 3 * Len(V) /\ n' = n + 1 /\ x' = V[(n % Len(V)) + 1]
        /\ r' = IF x \in (UNION {IF k = 0 THEN {<<>>} ELSE [0..(k - 1) -> 0..1] : k \in 0..2}) THEN 1 ELSE 2
====
