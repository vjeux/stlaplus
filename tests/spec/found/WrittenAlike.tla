---- MODULE WrittenAlike ----
(* 1..2 and {1, 2} are equal, but TLC writes them in two ways. a, b, c and e are NIL or 1..2 for a long time, and only then become {1, 2}: as a constant, as the value of d, whose list has {1, 2}, as something that has to be
   worked out, and in one branch of an IF. None of these may get the place that 1..2 has in a list. The steps are far from each other, because TLC does some states itself after each new value. TLC prints the variables during
   the search, from the states that the code has made: a trace would not do, because TLC works that out itself. *)
EXTENDS Integers, FiniteSets, TLC
CONSTANTS NIL, A
VARIABLES n, a, b, c, d, e
Some(k) == IF n % k = 0 THEN NIL ELSE 1..2
Init == n = 0 /\ a = NIL /\ b = NIL /\ c = NIL /\ d = A /\ e = NIL
Next == /\ n < 500 /\ n' = n + 1
        /\ d' = (IF n % 2 = 0 THEN {1, 2} ELSE A)
        /\ e' = (IF n = 401 THEN {1, 2} ELSE IF n > 401 THEN e ELSE Some(7))
        /\ \/ n < 101 /\ a' = Some(2) /\ b' = Some(3) /\ c' = Some(5)
           \/ n = 101 /\ a' = {1, 2} /\ UNCHANGED <<b, c>>
           \/ n = 201 /\ b' = d /\ UNCHANGED <<a, c>>
           \/ n = 301 /\ c' = (CHOOSE s \in {{n - 300, 2}, {n}} : Cardinality(s) = 2) /\ UNCHANGED <<a, b>>
           \/ n > 101 /\ n \notin {201, 301} /\ UNCHANGED <<a, b, c>>
        /\ (n \in {100, 104, 204, 304, 404} => PrintT(<<n, a, b, c, e>>))
====
