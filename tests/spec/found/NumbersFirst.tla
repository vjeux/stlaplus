---- MODULE NumbersFirst ----
(* m can be so many things that the analysis finds no form: it is a number from the start. 1..3 and {1, 2, 3} stay two ways to write one value, and TLC prints the one that it has. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, m, f
Big == [1..4 -> 0..9]
Init == n = 0 /\ m = [a |-> 1..3, b |-> <<>>] /\ f = [i \in 1..3 |-> <<>>]
Next == /\ n < 60 /\ n' = n + 1
        /\ m' = [a |-> IF n % 4 = 0 THEN 1..3 ELSE IF n % 4 = 1 THEN {1, 2, 3} ELSE {n * n, n + 5}, b |-> [i \in 1..4 |-> (n * i * i) % 10]]
        /\ f' = [f EXCEPT ![(n % 3) + 1] = IF Len(@) > 5 THEN <<>> ELSE Append(@, [x |-> n * 7, y |-> {n, n + 1}])]
        /\ (n % 7 = 0 => PrintT(<<n, m, f, m.b \in Big>>))
====
