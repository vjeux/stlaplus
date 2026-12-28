---- MODULE SubsetAsWrittenOther ----
\* As SubsetAsWritten, the other way round: TLC ends at <<2, 2>>, before it comes to the one that fails.
EXTENDS Integers
VARIABLES n, r
Three == {{3}} \X {2} \X {2}
Two == {2} \X {2}
Init == n = 0 /\ r = FALSE
Next == n < 9 /\ n' = n + 1 /\ r' = IF n < 6 THEN n \in 1..3 ELSE {y \in Two \cup Three : y[2] > n - 9} \subseteq {<<<<1, 1>>, n, 2>>}
====
