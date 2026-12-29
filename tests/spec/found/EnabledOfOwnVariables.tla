---- MODULE EnabledOfOwnVariables ----
\* Shapes of ENABLED in an instance for which the compiler has code: variables and lists of them behind UNCHANGED, conditions without primes, and a value for a variable.
EXTENDS Integers
VARIABLES x, y, n, out
J == INSTANCE EnabledOfOwnInst WITH v <- y, w <- x
X == INSTANCE EnabledOfOwnInst WITH v <- x + y, w <- y
Init == x \in {2, 5} /\ y \in {1, 5} /\ n = 0 /\ out = <<>>
Next == n < 60 /\ n' = n + 1 /\ x' = (y + 1) % 6 /\ y' = (x + y) % 6 /\ out' = <<J!C(n % 6, x), J!C(y, x), J!D(n % 6, x), J!D(y, x), J!D(y, n % 6), J!E(n % 6), J!G(n % 6), J!H(y, x), J!H(n % 6, x), J!K(y, x), J!K(n % 6, x), J!L(n % 6), X!C(x, y), X!C(x + y, n % 6), X!D(x + y, y), X!E(x), X!K(x + y, y), X!L(n % 6)>>
====
