---- MODULE KeptChanged ----
(* Refinement where a variable of the other specification stands for a definition whose value is a function. In a property TLC keeps that as it was written, and beside it what EXCEPT has changed. = needs all values, so there it works them out. Each step changes just one value of low, and which one
   is known in the property. *)
EXTENDS Integers
VARIABLES n, a, k
low == [i \in 1..3 |-> IF i = 3 THEN 60 \div (40 - k) ELSE a[i]]
Init == n = 0 /\ a = <<0, 0>> /\ k = 0
Next == n < 45 /\ n' = n + 1 /\ \/ \E i \in 1..2 : a' = [a EXCEPT ![i] = (@ + i) % 50] /\ k' = k
                                \/ a' = a /\ k' = n
Con == n < 4 \/ a[1] = n % 3 \/ n > 41
In == INSTANCE KeptChangedIn
Prop == In!Spec
====
