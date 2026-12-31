---- MODULE StringsBehindTheEnd ----
(* q gets longer by none, one or two strings that are not in it yet. Those come from a set that TLC keeps as it was written, so each of them has the number of a value, while what stands behind the end of q has none: there is no such string. Before, the code asked TLC for the value of that, and TLC did about half of these states. Nobody ever takes such an
   element, so nobody has to ask. *)
EXTENDS Integers, Sequences
VARIABLES n, q
\* form of q: sequence of 5 x one of 4
\* count: total: 533 by code, 0 with TLC, entered 1 times, 0 initial states by code
In(x) == \E j \in 1..Len(q) : q[j] = x
Few == {x \in {"a", "b", "c", "d"} : ~In(x)}
Batches == {<<>>} \cup {<<x>> : x \in Few} \cup {x \in Few \X Few : x[1] # x[2]}
Init == n = 0 /\ q = <<>>
Next == n < 9 /\ n' = n + 1 /\ \E bt \in Batches : q' = (IF Len(q) > 3 THEN <<>> ELSE q) \o bt
Fine == Len(q) < 7
====
