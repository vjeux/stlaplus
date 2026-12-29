---- MODULE SeveralLate ----
\* Filters that print while TLC lists them, for quantifiers over several names. A filter over tuples keeps equal members and its order until somebody sorts it.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
Kept(k) == {i \in UNION {{1, k}, {2}} : PrintT(<<"cond", i>>)}
Late(k) == {<<i, j>> \in UNION {{<<3, k>>, <<1, 2>>}, {<<2, 9>>}} : PrintT(<<"pair", i>>) /\ j # 9}
A(k) == \A i \in {}, j \in Kept(k) : i = j
B(k) == \E i \in Kept(k), j \in {}, l \in Kept(k) : i = j
C(k) == {i : i \in {}, j \in Kept(k)}
D(k) == \A i \in Kept(k), j \in {4, 5} : PrintT(<<"body", i, j>>)
E(k) == \E <<i, j>> \in Late(k), l \in Kept(1) : i + l > 4
F(k) == \E a, b \in {1, k}, c \in {5, 6}, d \in {<<1, 2>>} : a + b + c = 99
Pairs(k) == {<<i, j>> \in {<<3, k>>, <<1, 2>>, <<2, 9>>, <<1, 2>>, <<1, 2, 3>>, <<4>>} : j # 9}
G(k) == LET s == Pairs(k) IN <<Cardinality(s), \A p, q \in s : PrintT(<<p, q>>), s = {<<1, 2>>, <<3, k>>}, CHOOSE p \in s : TRUE>>
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<A(x), B(x), C(x), D(x), E(x), F(x), G(x)>>
====
