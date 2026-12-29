---- MODULE WholeNameInARound ----
\* The same inside of a definition that is worked out twice.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
Zero == TLCSet(5, 0) /\ TLCSet(6, 0)
ASSUME Zero
ASSUME LET RECURSIVE Z
           Z == LET RECURSIVE Y
                    Y == IF TLCGet(5) > 2 THEN 100 + TLCGet(5) ELSE IF TLCSet(5, TLCGet(5) + 1) THEN Y + 1 ELSE 0
                IN IF TLCGet(6) = 0 THEN IF TLCSet(6, 1) THEN <<Y, TLCSet(5, 0), Z>> ELSE 0 ELSE <<"second", Y, Y>>
       IN \A i \in {1} : PrintT(Z)
ASSUME Zero
A == LET RECURSIVE Z
         Z == LET RECURSIVE Y
                  Y == IF TLCGet(5) > 2 THEN 100 + TLCGet(5) ELSE IF TLCSet(5, TLCGet(5) + 1) THEN Y + 1 ELSE 0
              IN IF TLCGet(6) = 0 THEN IF TLCSet(6, 1) THEN <<Y, TLCSet(5, 0), Z>> ELSE 0 ELSE <<"second", Y, Y>>
     IN {Z : i \in {1}}
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<IF TLCSet(5, 0) /\ TLCSet(6, 0) THEN A ELSE 0>>
====
