---- MODULE SetsWrittenLater ----
(* TLC keeps S \X T as it was written when it comes into a state, and the code for that is another one than for sets with a list. The analysis before the search sees that `seen` can get one, so the code is that one from the start. Before, all of it was written once more as soon as the first such set came. *)
EXTENDS Integers
VARIABLES n, seen
\* form of seen: any
\* count: all code written once more: 0 times
Rows == {0, 1}
Keys(p) == IF p % 2 = 0 THEN Rows \X {p} ELSE {<<p, p>>}
Init == n = 0 /\ seen = {}
Next == n < 12 /\ n' = n + 1 /\ seen' = IF n < 6 THEN seen ELSE IF n = 6 THEN Keys(n) ELSE seen \cup Keys(n)
Spec == Init /\ [][Next]_<<n, seen>>
Fine == \A p \in seen : p[2] <= 12
====
