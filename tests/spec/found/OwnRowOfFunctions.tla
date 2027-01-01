---- MODULE OwnRowOfFunctions ----
\* java: OwnRow
\* A class of the user's for an operator that is called @@, as TLC's own one: here the second of two values counts, and the method is called for each @@, also in a long row. (TLC only knows the name of its method after it has come to its module TLC, so OwnRowSays stands in front.)
EXTENDS Integers, OwnRowSays, OwnRow
VARIABLE x
a :> b == [n \in {a} |-> b]
Row == "a" :> 1 @@ "b" :> 2 @@ "c" :> 3 @@ "a" :> 4 @@ "d" :> 5 @@ "e" :> 6 @@ "a" :> 7 @@ "f" :> 8 @@ "b" :> 9 @@ "a" :> x
Init == x = 0
Next == x < 2 /\ x' = x + 1 /\ Say(Row)
====
