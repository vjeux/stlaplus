---- MODULE WideInside ----
(* Sets that were always empty stand inside of a tuple, a record and a function. An action can fill them with more members than one word has bits for. The code for that has no place for them yet: TLC has to do it.
   It ended with an exception. *)
EXTENDS Integers
VARIABLES n, a, b, c
Wide == {i \in 0..100 : i % 5 = n % 5}
Init == n = 0 /\ a = <<{}, 1>> /\ b = [x |-> {}, y |-> 0..90] /\ c = [i \in 1..2 |-> {}]
Next == n < 300 /\ n' = n + 1 /\ a' = (IF n < 260 THEN a ELSE <<Wide, 1>>) /\ b' = (IF n < 270 THEN b ELSE [x |-> Wide, y |-> 0..91]) /\ c' = (IF n < 280 THEN c ELSE [c EXCEPT ![1 + (n % 2)] = Wide])
====
