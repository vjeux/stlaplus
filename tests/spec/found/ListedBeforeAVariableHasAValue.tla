---- MODULE ListedBeforeAVariableHasAValue ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS m1, m2, m3
VARIABLES n, o
Id(z9) == z9
Pair(z8, z9) == <<z8, z9>>
Init == n = 0 /\ o = 0
Next == n < 11 /\ n' = n + 1 /\ (LET f == [a \in {}, b \in {}, c \in {1} |-> 1] IN IF (TRUE => (f # <<7>> \/ TRUE)) THEN o' = 1 /\ (n = 5 => ((Append(<<>>, f)[1]) \in Seq(Nat) \/ TRUE)) ELSE o' = 2)
====
