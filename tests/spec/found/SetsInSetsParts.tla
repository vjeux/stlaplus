---- MODULE SetsInSetsParts ----
(* Several sets of sets: compared, one inside of the other, what they share, and as parts of a record and of a function. *)
EXTENDS Integers, FiniteSets, TLC
CONSTANTS a, b, c, d
VARIABLES n, s, t, r
M == {a, b, c, d}
Init == n = 0 /\ s = {{1}, {2, 3}} /\ t = {{7, 8, 9}} /\ r = [x |-> {{a}}, y |-> {{a, b}, {c}}]
Next == /\ n < 3 /\ n' = n + 1
        /\ \E x \in 1..4 : /\ s' = (IF x \in UNION s THEN s \ {{x}} ELSE {{x, x + 1}, {x + 5}} \cup s)
                           /\ t' = (IF s \cap t = {} THEN {{x} \cup y : y \in s} ELSE t \cap (s \cup {{7, 8, 9}}))
        /\ \E x \in M : r' = IF n % 2 = 0 THEN [r EXCEPT !.x = @ \cup {{x, a}}] ELSE [r EXCEPT !.y = (@ \ {{x}}) \cup {{x, d}}]
        /\ (n = 2 => PrintT(<<s, t, r, s = t, s \cap t, s \subseteq t, \A x \in s : \E y \in t : x \cap y # {}, s \subseteq SUBSET (1..8), r.x \subseteq r.y>>))
====
