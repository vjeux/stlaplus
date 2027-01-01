---- MODULE HeardInAnArgument ----
\* The argument prints, not the definition: each time that somebody asks for it. D has an answer for 1.
EXTENDS Integers, Sequences, FiniteSets, TLC
D(k) == IF k > 0 /\ k < 9 /\ k # 7 THEN {i \in 1..9 : i # k} ELSE {}
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<D(Print("argument", 1)), D(Print("argument", 1)), D(1)>>
====
