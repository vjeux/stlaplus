---- MODULE SetsInSetsHoles ----
(* Before the variables have their values, TLC takes the first member of the set of \A first, and then the others from the last one on. {1, 20} is taken out of s here, so {2, 21} is the first one. From n = 50 on it fails,
   because TLC can not compare it with 5, and {3, 22} is false: that must not come first, else there is no error. *)
EXTENDS Integers
VARIABLES n, s, t
Good(x) == IF n < 50 THEN TRUE ELSE IF 21 \in x THEN x = 5 ELSE x = {n % 4}
Init == n = 0 /\ s = {{1, 20}, {2, 21}, {3, 22}} /\ t = 0
Next == /\ n < 60
        /\ \A x \in s \ {{1, 20}} : Good(x)
        /\ n' = n + 1 /\ t' = n % 4
        /\ s' = (IF n % 5 = 0 THEN s \cup {{4 + (n % 5), 20 + (n % 5)}} ELSE {{1, 20}, {2, 21}, {3, 22}})
====
