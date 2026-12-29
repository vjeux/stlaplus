---- MODULE WithPrimeAround ----
\* A prime around a call into an instance, with a variable, an argument and a name of a LET in its place, and an instance whose WITH uses another one.
EXTENDS Integers, TLC
VARIABLES x, y, out
J(p) == INSTANCE WithInEnabledIn WITH v <- p
K(p) == INSTANCE WithInEnabledIn WITH v <- J(p)!T(1) + p
A(a) == a >= 0 /\ (J(x)!T(a))' > 3
B(a) == IF a < 0 THEN 0 ELSE (J(x)!U(a))' + J(a)!U(3)
C(a) == IF a < 0 THEN 0 ELSE K(a)!U(1) + (K(a)!T(2))'
D(a) == IF a < 0 THEN 0 ELSE LET z == J(a)!T(2) IN z + (J(z)!T(a))' + z'
E(a) == IF a < 0 THEN 0 ELSE J(a)!T(1) + (J(a)!T(1))'
F(a) == IF a < 0 THEN 0 ELSE E(x) + E(y) + C(a)
Init == x = 0 /\ y = 2 /\ out = <<>>
Next == x < 5 /\ x' = x + 1 /\ y' = (y * 3) % 7 /\ out' = <<A(x), B(x), B(y), C(x), D(y), E(x), F(x), F(y), (K(x)!U(1))', (K(y)!T(x))'>>
====
