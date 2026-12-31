---- MODULE OperatorThatPrintsInTheNextState ----
\* For the next state, TLC works an argument out again for each one who asks for it. That also holds for a definition that gets an operator, and for the arguments of that one.
EXTENDS Integers, Sequences, TLC
VARIABLES n, out
Same(y) == y + 1
G(F(_), x) == F(x) + F(x + 1) + x
Map(F(_), s) == [i \in 1..Len(s) |-> F(s[i]) + s[1]]
Late(F(_), x) == LET y == F(x) IN y + y + F(y)
Init == n = 0 /\ out = <<>>
Next == n < 3 /\ n' = n + 1 /\ out' = <<G(Same, Print("now", n)), G(Same, Print("then", n))', Map(LAMBDA z : z + z, <<Print("list", n), n>>)', Late(LAMBDA z : Print(<<"in", z>>, z) + z, n)', Late(Same, Print("late", n))'>>
====
