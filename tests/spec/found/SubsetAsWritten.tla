---- MODULE SubsetAsWritten ----
\* TLC takes the members of a union in the order in which it is written. The first one of these can't be compared with the pair in the other set. If they are sorted, <<2, 2>> comes first, and is not in it.
EXTENDS Integers
VARIABLES n, r
Three == {{3}} \X {2} \X {2}
Two == {2} \X {2}
Init == n = 0 /\ r = FALSE
Next == n < 9 /\ n' = n + 1 /\ r' = IF n < 6 THEN n \in 1..3 ELSE {y \in Three \cup Two : y[2] > n - 9} \subseteq {<<<<1, 1>>, n, 2>>}
====
