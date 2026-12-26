---- MODULE ViewMade ----
(* The same with a view that is worked out: then the number of its value is the key. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, s, m, t
Init == n = 0 /\ s = "a" /\ m = {} /\ t = <<1, "x">>
Next == /\ n < 40 /\ n' = n + 1
        /\ s' = (IF n % 3 = 0 THEN <<n % 2>> ELSE IF n % 3 = 1 THEN "a" ELSE {n % 5})
        /\ \E k \in 1..3 : m' = (IF Cardinality(m) > 4 THEN {} ELSE m \cup {[type |-> "m", of |-> n % 7, to |-> {j \in 1..12 : (j * n) % (k + 2) = 1}]}) /\ t' = <<k, IF k = 1 THEN "x" ELSE "y">>
        /\ (n % 5 = 0 => PrintT(<<n, s, m, t>>))
View == <<s, Cardinality(m), {x.of : x \in m}, n>>
====
