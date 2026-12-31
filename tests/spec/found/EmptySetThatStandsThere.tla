---- MODULE EmptySetThatStandsThere ----
\* {} is one object for all who ask. Each use counts, whoever puts something into it makes a new set, and x = {} is answered without comparing anything if x is a set that is sorted already.
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT K
VARIABLES n, out
E(x) == {}
S(x) == CASE x = 0 -> {} [] x = 1 -> {3, 1, 2} [] x = 2 -> 1..0 [] x = 3 -> 1..3 [] x = 4 -> SUBSET {} [] x = 5 -> {{}} [] x = 6 -> {i \in 1..3 : i > 5} [] OTHER -> {i \in 1..3 : i > 2}
Asks(s) == <<s = {}, s # {}, {} = s, {} # s, IF s = {} THEN 1 ELSE 2, ~(s = {}) /\ s # {}, s = E(1)>>
Uses(x) == <<{} \cup {x}, E(x), {x} \cup {}, {}, {} \cap {x}, {} \ {x}, {x} \ {}, {} \subseteq {x}, x \in {}, Cardinality({}), SUBSET {}, UNION {}, [i \in {} |-> i], \E i \in {} : FALSE, \A i \in {} : FALSE, {i + 1 : i \in {}}, <<{}, {{}}>>, [a |-> {}], ToString({}), {} = K>>
Init == n = 0 /\ out = <<>>
Next == n < 8 /\ n' = n + 1 /\ out' = <<Asks(S(n)), Uses(n), E(n), [i \in 1..2 |-> {}], [[i \in 1..2 |-> {}] EXCEPT ![1] = @ \cup {n}]>>
====
