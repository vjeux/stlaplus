---- MODULE KnownWords ----
(* The same expression over five intervals: the code knows where each of them begins, but not where it ends. It is one question, and once code had been written for the question with the first interval,
   that code answered for the other ones, too. So `good` was wrong, and states were missing. *)
EXTENDS Integers, FiniteSets
VARIABLES n, s, v, good
Node == 1..9
One(a, b, c, r) == ((a * b + c) % 5) # 2 \/ ((a + b) \in r /\ (a \in s \/ c \in s)) \/ (((b * c) % 3) = 1 /\ (a + c) \in r)
Big(r) == \A a \in Node : \E b \in Node : \A c \in Node : One(a, b, c, r) /\ ((a = 1 /\ b = 1) => 3 \in r)
Good(r, w) == Cardinality(r) < 90 /\ w < 9 /\ Big(r)
Init == n = 0 /\ s = {} /\ v = [i \in 1..6 |-> 0] /\ good = {}
Next == /\ n' = (n + 1) % 17
        /\ \E x \in 1..7 : s' = IF x \in s THEN s \ {x} ELSE s \cup {x}
        /\ v' = [v EXCEPT ![(n % 6) + 1] = 1 - @]
        /\ good' = (IF Good(1..n, v[1]) THEN {1} ELSE {}) \cup (IF Good(2..n, v[2]) THEN {2} ELSE {}) \cup (IF Good(3..n, v[3]) THEN {3} ELSE {})
                   \cup (IF Good(4..n, v[4]) THEN {4} ELSE {}) \cup (IF Good(5..n, v[5]) THEN {5} ELSE {})
====
