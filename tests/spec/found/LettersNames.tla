---- MODULE LettersNames ----
(* The same strings as arguments of a function, by a set and by :> and @@. *)
EXTENDS Integers, Sequences, TLC
VARIABLES n, f
Init == n = 0 /\ f = ("m" :> 1)
Next == n < 40 /\ n' = n + 1 /\ \E x \in 1..2 : f' = (IF n < 20 THEN f ELSE IF n < 30 THEN [y \in {IF x = 1 THEN "Ω" ELSE "©"} |-> 1] ELSE IF x = 1 THEN ("m" :> 1 @@ "Ω" :> 2) ELSE ("m" :> 1 @@ "©" :> 2))
====
