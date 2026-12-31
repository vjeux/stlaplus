---- MODULE SetsAsBounds ----
\* Loops over sets whose members stand in a list already or don't, and CHOOSE from them: TLC sorts such a set first, takes the next member before it looks at the body, and goes through the set that it had in the beginning.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES s, n, out
Pick(t) == CHOOSE x \in t : \A y \in t : x <= y
RECURSIVE Sum(_)
Sum(t) == IF t = {} THEN 0 ELSE LET x == CHOOSE x \in t : TRUE IN x + Sum(t \ {x})
In(t) == <<\E x \in t : x > 4, \A x \in t : x < 9, {x * 2 : x \in t}, {x \in t : x % 2 = 0}, [x \in t |-> x + 1], CHOOSE x \in t : x > n \/ x = Pick(t), Sum(t), {{y \in t : y < x} : x \in t}, \E x \in t, y \in t : x + y = 7>>
Init == s = {4, 2, 7} /\ n = 0 /\ out = <<>>
Next == n < 7 /\ n' = n + 1 /\ s' = (IF n % 2 = 0 THEN s \cup {n + 3, 1} ELSE s \ {n + 1}) /\ out' = <<In(s), In(s' \cup {9 - n}), In(n..(n + 3)), Sum(DOMAIN <<5, 6, 7>>), Pick({8, 3 + n, 5}), \E x \in DOMAIN [i \in {3, 1} |-> i] : x = n>>
====
