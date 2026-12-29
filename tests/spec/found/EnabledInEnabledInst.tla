---- MODULE EnabledInEnabledInst ----
EXTENDS Integers
VARIABLES v, w
vars == <<v, w>>
Keep(a) == UNCHANGED a
Un(a) == ENABLED (v' = 1 /\ w' = 2 /\ UNCHANGED a)
With(F(_), a) == ENABLED (v' = 1 /\ w' = 2 /\ F(a))
Tuple(i, j) == ENABLED (v' = i /\ w' = j /\ Un(<<v, w>>))
One(i, j) == ENABLED (v' = i /\ w' = j /\ Un(v))
Named(i, j) == ENABLED (v' = i /\ w' = j /\ Un(vars))
Let(i, j) == ENABLED (v' = i /\ w' = j /\ (LET a == vars IN ENABLED (v' = 1 /\ w' = 2 /\ UNCHANGED a)))
Passed(i, j) == ENABLED (v' = i /\ w' = j /\ With(Keep, v))
Plain(i, j) == ENABLED (v' = i /\ w' = j /\ ENABLED (v' = 1 /\ w' = 2 /\ UNCHANGED vars))
====
