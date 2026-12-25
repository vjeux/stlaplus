---- MODULE E ----
(***************************************************************************)
(* Three chains 0..N.  A state of a chain can go on, or end in a leaf.     *)
(*                                                                         *)
(* Holds is true for every behavior: where leaf is TRUE, leaf \/ x = N is  *)
(* TRUE as well.                                                           *)
(*                                                                         *)
(* Work is always TRUE.  It only takes time, and so decides in which order *)
(* the workers finish.  With FIRST in the environment, chain 1 is faster   *)
(* than the others.  Without it, the states that are explored in the first *)
(* three seconds take a little longer than three seconds.                  *)
(***************************************************************************)
EXTENDS Naturals, TLC, IOUtils

CONSTANT N

VARIABLES c, x, leaf

vars == <<c, x, leaf>>

Seconds == IF "FIRST" \in DOMAIN IOEnv
           THEN IF leaf THEN "0.1638" ELSE IF c = 1 THEN "0.1092" ELSE "2"
           ELSE IF TLCGet("duration") < 3
                THEN IF leaf THEN "3.4" ELSE "3.2"
                ELSE "0"

Work == IOExec(<<"sleep", Seconds>>).exitValue = 0

Init == c \in 1..3 /\ x = 0 /\ leaf = FALSE

Step == /\ ~leaf
        /\ x < N
        /\ c' = c
        /\ \/ x' = x + 1 /\ leaf' = FALSE
           \/ x' = x /\ leaf' = TRUE

Next == Work /\ Step

Spec == Init /\ [][Next]_vars

Holds == ([]<>leaf) => ([]<>(leaf \/ x = N))
====
