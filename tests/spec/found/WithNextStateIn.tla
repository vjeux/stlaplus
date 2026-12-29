---- MODULE WithNextStateIn ----
EXTENDS Integers
VARIABLE v
Up(a) == v' > v + a
Then(a) == a + v'
Later(a) == IF a > 5 THEN 0 ELSE Then(a) + Then(a + 1)
====
