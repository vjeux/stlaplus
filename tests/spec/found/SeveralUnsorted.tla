---- MODULE SeveralUnsorted ----
\* Sets of functions that print and fail in their condition, beside an empty set: TLC lists them before it takes the first member, and the error comes from there.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
Lazy(k) == {i \in Nat \cup {} : PrintT(<<"first", i>>)}
Fil(k) == {i \in (SUBSET (1..2)) : PrintT(<<"fil", i>>) /\ i # {}}
Risk(k) == {f \in [1..2 -> SUBSET (1..12)] : PrintT("risk") /\ 1 \div k > 0}
A(k) == \A i \in {}, j \in Risk(k) : i = j
B(k) == \E i \in Risk(1), j \in {}, l \in Risk(k) : i = j
C(k) == {i : i \in {}, j \in Risk(k)}
D(k) == \A i \in {1, 2}, j \in Risk(1) : PrintT("body") /\ FALSE
Unsorted(k) == {<<i, j>> \in {<<3, k>>, <<1, 2>>, <<2, 9>>, <<1, 2>>} : j # 9}
E(k) == LET s == Unsorted(k) IN <<Cardinality(s), \A p, q \in s : PrintT(<<p, q>>), s = {<<1, 2>>, <<3, k>>}, CHOOSE p \in s : TRUE>>
F(k) == \E a, b \in {1, k}, c \in {5, 6}, d \in {<<1, 2>>} : a + b + c = 99
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<A(0), B(0), C(0), D(x), E(x), F(x)>>
====
