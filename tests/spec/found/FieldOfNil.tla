---- MODULE FieldOfNil ----
(* A field of an entry that is NIL or one of some records. TLC fails when it is NIL, and when the record has no such field. *)
EXTENDS Integers
CONSTANT NIL
VARIABLES n, r, v
Init == n = 0 /\ r = NIL /\ v = 0
Next == n < 60 /\ n' = n + 1 /\ r' \in {NIL, [c |-> n % 3, d |-> 1], [c |-> 2]} /\ v' = (IF n = 50 THEN r.d ELSE IF r = NIL THEN 0 ELSE r.c)
====
