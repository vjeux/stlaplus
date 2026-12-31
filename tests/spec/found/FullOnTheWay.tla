---- MODULE FullOnTheWay ----
(* Append to a sequence with sixteen elements, only to look at it: nobody keeps what comes out, so no form gets wider. The code may only leave it to a wider form if the value goes into one. Else TLC would do every such state, in place of one answer. *)
EXTENDS Integers, Sequences
VARIABLES q, n
\* count: total: 1996 by code, 0 with TLC, entered 1 times, 0 initial states by code
Init == q = <<>> /\ n = 0
Next == /\ n < 2000 /\ n' = n + 1
        /\ q' = IF Len(q) < 16 THEN Append(q, n % 3) ELSE [q EXCEPT ![(n % 16) + 1] = Append(q, n % 3)[17]]
Fine == Len(q) <= 16 /\ Len(Append(q, 1)) = Len(q) + 1
====
