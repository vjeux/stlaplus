---- MODULE LevelsInFrontOfAnInstance ----
(* SANY finds out the levels of Naturals, Sequences and LevelsInFrontOfAnInstanceA without sets. Here it comes to an INSTANCE with something to put in, which
   needs the sets of all of them. The property then asks for the level of an expression with names from outside. *)
EXTENDS Naturals, Sequences
VARIABLES x, log
I == INSTANCE LevelsInFrontOfAnInstanceA WITH v <- Len(log), Limit <- 3
Init == x = 0 /\ log = <<>>
Next == \/ x < 3 /\ x' = x + 1 /\ log' = Append(log, x)
        \/ x = 3 /\ x' = 0 /\ log' = <<>>
Spec == Init /\ [][Next]_<<x, log>> /\ WF_<<x, log>>(Next)
Inv == I!Small /\ x = Len(log)
Reaches(n) == LET here == n IN <>(x = here)
Live == Reaches(2) /\ I!Full
====
