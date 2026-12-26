---- MODULE SetsInSetsWalks ----
(* What TLC does with the members of a set of sets one after the other: CHOOSE takes the first one, and \E in an action makes a next state for each, both in TLC's order. {n % 3, 30} is written first, but does not always come
   first. A member that was taken out is no member any more, and neither is {}, though all bits behind the last member are 0. All of this goes into variables, which TLC prints in other steps: it does a step with PrintT itself. *)
EXTENDS Integers, FiniteSets, TLC
VARIABLES n, s, t, first, in, some
In == {{n % 3, 30}, {(n + 1) % 4, 20 + (n % 3)}, {5, 6 + (n % 2), 7}} \cup s
Out == In \ {{(n + 1) % 4, 20 + (n % 3)}, {n % 2, 20}}
Init == n = 0 /\ s = {{1, 20}, {2, 21, 22}} /\ t = {} /\ first = <<{}, {}>> /\ in = <<>> /\ some = {}
Next == /\ n < 60 /\ n' = n + 1
        /\ (n % 5 = 4 => PrintT(<<n, s, t, first, in, some>>))
        /\ first' = <<CHOOSE x \in In : 30 \notin x, CHOOSE x \in Out : TRUE>>
        /\ in' = <<{n % 2, 20} \in Out, {(n + 1) % 4, 20 + (n % 3)} \in Out, {n % 4, 23} \in s, {} \in Out, {} \in s, {5, 6, 7} \in Out>>
        /\ some' = {y \in Out : Cardinality(y) = 2 /\ n % 3 \in y}
        /\ s' = {{n % 3, 20}, {n % 5, 21, 22}} \ {{0, 20}}
        /\ IF n % 5 = 4 THEN t' = {} ELSE \E x \in {In} : t' = CHOOSE y \in x : \A z \in x : Cardinality(z) <= Cardinality(y)
====
