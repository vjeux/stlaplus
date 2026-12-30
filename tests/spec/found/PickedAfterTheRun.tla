---- MODULE PickedAfterTheRun ----
\* In a POSTCONDITION, a definition stands in the chain of names with a value.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
INSTANCE TLCExt
Has(n) == \E s \in CounterExample.state : s[1] = n
Many(n) == Cardinality({f \in [0..1 -> 0..2] : Has(f[0] + n)})
Post == PrintT(<<Cardinality(CounterExample.state), Many(1), Many(2), Many(3)>>)
Inv == x < 2
Init == x = 0 /\ out = 0
Next == x < 3 /\ x' = x + 1 /\ out' = x
====
