---- MODULE PlainAny ----
\* Sequences of sets that are written as `{}` and as `1..0`: the row has no place for the form of a value until a state needs it.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y
Init == x = <<>> /\ y = {}
Next == \/ /\ Len(x) < 4
           /\ \/ x' = Append(x, {}) \/ x' = Append(x, 1..0) \/ x' = Append(x, {1}) \/ x' = Append(x, 1..1) \/ x' = Append(x, y) \/ x' = x \o <<{}, 1..0>>
           /\ UNCHANGED y
        \/ /\ Len(x) > 1 /\ y' = x[1] \cup x[2] /\ x' = Tail(x)
        \/ /\ Len(x) = 0 /\ y' = 1..0 /\ x' = <<1..0>>
Odd == ~(Len(x) = 4 /\ x[4] = {} /\ x[2] = {1} /\ y = {1})
====
