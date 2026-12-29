---- MODULE ConstFree ----
\* An instance of a module without constants and variables: TLC works out the definitions of that module, too, in the order of the modules.
EXTENDS Integers, TLC
CONSTANT K
VARIABLES v, out
J == INSTANCE ConstFreeIn
Early == J!Helper(1) + J!Drawn(1) - J!Drawn(0)
Use(a) == IF a > 100 THEN 0 ELSE J!Helper(a) + J!Base
Twice == Use(1) + Use(2)
OpK == Use(3)
Init == v = 0 /\ out = <<>>
Next == v < 3 /\ v' = v + 1 /\ out' = <<K, Early, Twice, Use(v), J!Drawn(v) - J!Drawn(0), J!Own>>
====
