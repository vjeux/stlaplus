---- MODULE SetsInSetsKnown ----
(* The same long expression over two sets that are made from the same two members. The code knows which one is there: the first in Of(1), the second in Of(2). The expression is long and reads little, so it becomes a question, and
   there is code for the question from where it was asked first. That code must not answer for the other set. *)
EXTENDS Integers, FiniteSets
VARIABLES n, v, good
Node == 1..12
Has(s, r) == \E x \in r : x[2] = s
One(a, b, c, r) == \/ ((a * b + c) % 5) # 2 \/ Has({b, 10 + (n % 6)}, r)
                   \/ Has({a, c + 9}, r) \/ Has({b, c + 9}, r) \/ Has({c, a + 9}, r) \/ Has({c, b + 9}, r) \/ Has({a, b + 9}, r)
Big(r) == \A a \in Node : \E b \in Node : \A c \in Node : One(a, b, c, r)
Good(r, w) == Cardinality(r) < 90 /\ w < 9 /\ Big(r)
Of(k) == {x \in {<<1, {1 + (n % 7), 10 + (n % 6)}>>, <<2, {1 + (n % 5), 11 + (n % 4)}>>} : x[1] = k}
Init == n = 0 /\ v = [i \in 1..6 |-> 0] /\ good = {}
Next == /\ n' = (n + 1) % 61
        /\ v' = [v EXCEPT ![(n % 6) + 1] = 1 - @]
        /\ good' = (IF Good(Of(1), v[1]) THEN {1} ELSE {}) \cup (IF Good(Of(2), v[2]) THEN {2} ELSE {})
====
