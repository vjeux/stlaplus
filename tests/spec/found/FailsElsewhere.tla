---- MODULE FailsElsewhere ----
(* z2 is always 2, whatever z1 is, but TLC has to work out z1 for it, and that fails for x = 501. The code knew the value of z2 as soon as z1 had been worked out in the other branch, and left z1 out here: the error did not come. *)
EXTENDS Integers, Sequences
VARIABLES x, a
f == [i \in 1..500 |-> i + 1]
Init == x = 1 /\ a = 0
Next == /\ x' = IF x < 900 THEN x + 1 ELSE 1
        /\ LET z1 == <<f[x], 1>> z2 == Len(z1) IN a' = IF x < 100 THEN z1[1] + z2 ELSE z2
====
