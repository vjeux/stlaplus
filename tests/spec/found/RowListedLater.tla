---- MODULE RowListedLater ----
\* A function that TLC hasn't listed yet, in a long row of functions: it does so when @@ asks for it, and its values are worked out then, behind the functions in front of it. In the last step that fails, and the error is one of @@.
EXTENDS Integers, TLC
VARIABLE x
F(n) == [k \in 1..3 |-> IF PrintT(<<"value", k>>) THEN k * n ELSE 0]
G(n) == [[k \in 20..22 |-> n] EXCEPT ![21] = IF PrintT("except") THEN -n ELSE 0]
Bad(n) == [k \in 30..32 |-> IF n = 3 /\ k = 31 THEN n.a ELSE k]
Say(s, n) == IF PrintT(s) THEN n ELSE 0
Row(n) == Say("1", 11) :> 1 @@ Say("2", 12) :> 1 @@ Say("3", 13) :> 1 @@ Say("4", 14) :> 1 @@ F(n) @@ Say("5", 15) :> 1 @@ Say("6", 16) :> 1 @@ G(n) @@ Say("7", 17) :> 1 @@ [k \in {5, 1, 9} |-> Say("last", k)] @@ Bad(n) @@ Say("8", 18) :> 1
Init == x = 1
Next == x < 4 /\ x' = x + 1 /\ PrintT(Row(x)) /\ LET f == F(x) IN PrintT(1 :> 9 @@ 2 :> 9 @@ 30 :> 9 @@ 31 :> 9 @@ 32 :> 9 @@ 33 :> 9 @@ 34 :> 9 @@ f @@ f @@ 3 :> 8) /\ PrintT(f)
====
