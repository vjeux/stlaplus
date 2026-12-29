---- MODULE TheoremsOfAnInstance ----
\* Names of theorems inside of instances: they need what stands in place of k and v, themselves or through what a further instance puts there, and some ask for the next state.
EXTENDS Integers, TLC
VARIABLES x, y, out
J == INSTANCE TheoremsOfAnInstanceIn WITH k <- 1, v <- x
K(p) == INSTANCE TheoremsOfAnInstanceIn WITH k <- 2, v <- p + y
M == INSTANCE TheoremsOfAnInstanceBetween WITH m <- 1, u <- x + y
N(p) == INSTANCE TheoremsOfAnInstanceBetween WITH m <- 2, u <- p
\* What stands in place asks for p in the next state, inside of ENABLED.
E(p) == INSTANCE TheoremsOfAnInstanceIn WITH k <- 1, v <- (IF ENABLED (x' = 1 /\ y' = 0 /\ out' = 0 /\ p' = 1) THEN 1 ELSE 9)
A(a) == <<J!Low, J!Far(a), J!Pairs(a), K(a)!Low, K(a)!Far(a), K(a)!Pairs(a), J!Next2(a), K(a)!Next2(a), K(a)!Steps(a)>>
B(a) == <<M!In(a), M!Deep(a), M!Two(a), M!Mine, M!Grows(a), N(a)!In(a), N(a)!Deep(a), N(a)!Two(a), N(a)!Mine, N(a)!Grows(a)>>
C(a) == IF a > 50 THEN <<>> ELSE <<E(a)!Low, E(a)!Far(1), J!Said, K(a)!Said>>
D(c) == IF c > 50 THEN <<>> ELSE <<A(x), A(y), B(x), B(y), C(x), C(y)>>
Init == x = 0 /\ y = 0 /\ out = <<>>
Next == x < 4 /\ x' = x + 1 /\ y' = (y + x) % 3 /\ out' = <<A(x), B(x), C(y), D(1)>>
====
