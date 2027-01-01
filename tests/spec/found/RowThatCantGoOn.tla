---- MODULE RowThatCantGoOn ----
\* In a long row of functions, TLC compares each argument with all the ones before. In the third step, the eighth can't be compared with the first. That's the error, and not that the ninth is no function. Nobody has worked out the ninth by then.
EXTENDS Integers, TLC
VARIABLE x
Row(n) == 1 :> 1 @@ 2 :> 2 @@ 3 :> 3 @@ 4 :> 4 @@ 5 :> 5 @@ 6 :> 6 @@ (IF PrintT("seven") THEN 7 ELSE 0) :> 7 @@ (IF n = 2 THEN "eight" ELSE 8) :> 8 @@ (IF PrintT("nine") /\ n = 2 THEN n ELSE 9 :> n) @@ (IF PrintT("ten") THEN 10 ELSE 0) :> 10
Init == x = 0
Next == x < 4 /\ x' = x + 1 /\ PrintT(Row(x))
====
