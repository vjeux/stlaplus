---- MODULE RowThatIsNoFunction ----
\* As RowThatCantGoOn: in a long row of functions with @@, one is a number. Nobody has worked out the next one by then.
EXTENDS Integers, TLC
VARIABLE x
Row(n) == "a" :> 1 @@ "b" :> 2 @@ "c" :> 3 @@ "d" :> 4 @@ "e" :> 5 @@ [a |-> 6, f |-> 7] @@ "g" :> 7 @@ (IF n = 2 THEN n ELSE "h" :> n) @@ (IF PrintT("nine") THEN "i" ELSE "a") :> 9
Init == x = 0
Next == x < 4 /\ x' = x + 1 /\ PrintT(Row(x))
====
