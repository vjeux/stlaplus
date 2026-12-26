---- MODULE AsksInOnePart ----
(* The code leaves one part of the first action to TLC, and does the other part itself. It does not write what stands behind the place where it asks, and it has to count the next states of the other actions as before.
   States were missing. *)
EXTENDS Integers, TLC
VARIABLES n, a, b, c
A1 == n < 30 /\ (a' = (CASE TLCGet("level") > 90 -> 1 [] OTHER -> 2) \/ a' = (b + 1) % 5) /\ b' = b /\ c' = c /\ n' = n + 1
A2 == n < 30 /\ a' = (a + 1) % 5 /\ b' = b /\ c' = c /\ n' = n + 1
A3 == n < 30 /\ a' = a /\ b' = (b + n) % 5 /\ c' = c /\ n' = n + 1
A4 == n < 30 /\ a' = a /\ b' = b /\ c' = (c + 1) % 30 /\ n' = n + 1
Init == n = 0 /\ a = 0 /\ b = 3 /\ c = 0
Next == A1 \/ A2 \/ A3 \/ A4
Con == TLCGet("level") < 20
====
