---- MODULE Warned ----
(* The counterexample is there from the start: back to 0 again and again. TLC prints a warning for the field that r does not have, but only behind the first place to which the search could go back. So it must not go there: TLC would have printed nothing yet. *)
EXTENDS Integers
VARIABLES n, r
Init == n = 0 /\ r = [a |-> 0]
Up == n < 3000 /\ n' = n + 1 /\ r' = IF n = 50 THEN [r EXCEPT !.b = 1] ELSE r
Back == n > 0 /\ n' = 0 /\ UNCHANGED r
Next == Up \/ Back
Spec == Init /\ [][Next]_<<n, r>> /\ WF_<<n, r>>(Next)
Prop == <>(n = 2000)
====
