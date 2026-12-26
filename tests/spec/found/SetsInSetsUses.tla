---- MODULE SetsInSetsUses ----
(* A set of sets as the domain of a function, in products, as a part of records and tuples, and in larger sets. *)
EXTENDS Integers, FiniteSets, TLC
VARIABLES n, s, t
Init == n = 0 /\ s = {{20, 21, 22}, {1, 2}, {3}} /\ t = {}
Next == /\ n < 60 /\ n' = n + 1 /\ s' = (IF Cardinality(s) > 3 THEN {{n % 4, (n % 3) + 10}} ELSE s \cup {{n % 5, (n % 5) + 14}})
        /\ LET f == [x \in s |-> Cardinality(x)] p == {<<x, n % 4>> : x \in s} \cup {<<{n % 5}, n % 3>>} q == {[a |-> x, b |-> n % 2 = 0] : x \in s} IN
             /\ t' = {x[1] : x \in {y \in p : y[2] > 0}}
             /\ (n % 7 = 0 => PrintT(<<n, s, t, f, CHOOSE x \in s : \A y \in s : f[y] <= f[x], p, q, CHOOSE x \in p : TRUE, s \X t, {{x, y} : x \in s, y \in s}, {{x} : x \in s}, {s, {{1}}, {{7}}}, UNION {{x, {n % 5}} : x \in s}>>))
====
