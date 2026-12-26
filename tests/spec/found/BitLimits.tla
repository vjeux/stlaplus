---- MODULE BitLimits ----
(* A set whose members stand in a list has a bit for each value of the list, up to 256 of them. With more, the set has a number, as in blood-tla: a is just inside of that, and b just outside. Nobody knows from the start what c and d can have, as the members
   come from a function that is applied to a name of the model: their lists only grow while the search runs, up to 256 values for c and to 257 for d. *)
EXTENDS Integers, FiniteSets
VARIABLES n, a, b, c, d
\* form of a: bits 256
\* form of b: any
Init == n = 0 /\ a = {} /\ b = {} /\ c = {} /\ d = {}
Next == /\ n < 300 /\ n' = n + 1
        /\ a' = (IF n % 40 = 39 THEN 1..256 \ a ELSE a \cup {((n * 7) % 256) + 1, 256 - ((n * 3) % 256)})
        /\ b' = (IF n % 40 = 39 THEN {k \in 1..257 : k \notin b} ELSE b \cup {((n * 7) % 257) + 1, 257 - ((n * 3) % 257)})
        /\ c' = (IF n < 256 THEN c \cup {<<n, n>>} ELSE c \ {<<n - 256, n - 256>>})
        /\ d' = (IF n < 257 THEN d \cup {<<n, n>>} ELSE d \ {<<n - 257, n - 257>>})
Inv == Cardinality(a) < 257 /\ Cardinality(b) < 258 /\ Cardinality(c) < 257 /\ Cardinality(d) < 258
====
