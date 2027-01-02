---- MODULE WithinAnOperatorThatIsHandedOn ----
\* The instance gets the operator as an argument.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
Plus(x) == x + 1
State(x) == x + n
I(F(_)) == INSTANCE WithinOperator WITH Op <- F
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<<<I(Plus)!D(1), I(Plus)!D(1), I(State)!D(1), I(State)!D(1)>>>>
====
