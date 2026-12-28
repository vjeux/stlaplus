---- MODULE MistakeInTheStore ----
(* The code for whole states is there, and then something fails, here a mistake for a test: the store has to hand everything to TLC. It asked for the length of a piece of code that it had forgotten already, so the run ended with a NullPointerException, and then "No error has been found". *)
\* compiler: -Dstla.compile.first=0 -Dstla.compile.slip=3
EXTENDS Integers
VARIABLES n, k
Init == n = 0 /\ k \in 0..3
Next == n < 40 /\ n' = n + 1 /\ k' \in {k, (k + n) % 7}
Inv == n + k < 60
====
