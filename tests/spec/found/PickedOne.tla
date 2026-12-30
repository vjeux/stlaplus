---- MODULE PickedOne ----
\* Whether something is a member of a filter: TLC first asks the set below, and works out the condition once, and only for a member of that set.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
S(n) == {f \in [0..1 -> 0..Print(<<"below", n>>, 2)] : PrintT(<<"asked", f, n>>) /\ \A i \in 0..1 : f[i] < n + i}
Big(n) == {m \in Nat : m > n /\ \A k \in 2..(m - 1) : m % k # 0}
Twice(n) == {t \in {s \in SUBSET (0..3) : PrintT(<<"inner", s>>) /\ Cardinality({e \in s : e < 9}) = n} : PrintT(<<"outer", t>>) /\ \E e \in t : e = 1}
Pairs(n) == {<<p, q>> \in Nat \X (0..3) : \A k \in 0..n : p < q + k}
C == {f \in [0..2 -> 0..2] : \E i \in 0..1 : f[i] # f[2]}
Init == x = 0 /\ out = 0
Next == x < 3 /\ x' = x + 1 /\ out' = <<[i \in 0..1 |-> i] \in S(x), [i \in 0..1 |-> 3] \in S(x), <<1, 2>> \in S(1), 7 \in Big(x), 9 \in Big(x), {1, x} \in Twice(2), {0, 5} \in Twice(2), <<x, 1>> \in Pairs(1), <<1, x>> \notin Pairs(0), <<1, 4>> \in Pairs(9), [i \in 0..2 |-> x] \in C>>
====
