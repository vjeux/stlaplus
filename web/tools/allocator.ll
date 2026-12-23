
; What `clang` beside this file adds to Blood's allocator, whose functions are called @stla_inner_* then: a lock, since threads
; share it, and the knowledge which memory was never used. That is zero already, so a large heap costs nothing before it is used.

@stla_owner = private global i32 0, align 4
@stla_depth = private global i32 0, align 4
; Everything from here on was never written.
@stla_high = private global i32 0, align 4
declare i32 @llvm.wasm.memory.atomic.wait32(ptr, i32, i64)

; A thread is known by the address of one of its own variables. It may take the lock again while it has it.
define private void @stla_lock() noinline #0 {
entry:
  %t = call ptr @llvm.threadlocal.address.p0(ptr @__blood_wasm_errno)
  %a = ptrtoint ptr %t to i32
  ; Never 0, which stands for nobody.
  %me = or i32 %a, 1
  %o = load atomic i32, ptr @stla_owner acquire, align 4
  %mine = icmp eq i32 %o, %me
  br i1 %mine, label %again, label %try
try:
  %x = cmpxchg ptr @stla_owner, i32 0, i32 %me acquire monotonic, align 4
  %ok = extractvalue { i32, i1 } %x, 1
  br i1 %ok, label %again, label %busy
busy:
  %seen = extractvalue { i32, i1 } %x, 0
  %w = call i32 @llvm.wasm.memory.atomic.wait32(ptr @stla_owner, i32 %seen, i64 20000)
  br label %try
again:
  %d = load i32, ptr @stla_depth, align 4
  %d1 = add i32 %d, 1
  store i32 %d1, ptr @stla_depth, align 4
  ret void
}
define private void @stla_unlock() noinline #0 {
entry:
  %d = load i32, ptr @stla_depth, align 4
  %d1 = sub i32 %d, 1
  store i32 %d1, ptr @stla_depth, align 4
  %last = icmp eq i32 %d1, 0
  br i1 %last, label %open, label %done
open:
  store atomic i32 0, ptr @stla_owner release, align 4
  br label %done
done:
  ret void
}
; 64 bytes more than asked for: the allocator rounds up, and writes a header behind each piece.
define private void @stla_used(ptr %p, i32 %size) #0 {
entry:
  %a = ptrtoint ptr %p to i32
  %s = add i32 %size, 64
  %e = add i32 %a, %s
  %h = load i32, ptr @stla_high, align 4
  %more = icmp ugt i32 %e, %h
  %n = select i1 %more, i32 %e, i32 %h
  store i32 %n, ptr @stla_high, align 4
  ret void
}
define private noalias ptr @__blood_wasm_alloc(i32 %size, i32 %align) #0 {
entry:
  call void @stla_lock()
  %r = call ptr @stla_inner_alloc(i32 %size, i32 %align)
  call void @stla_used(ptr %r, i32 %size)
  call void @stla_unlock()
  ret ptr %r
}
define private void @__blood_wasm_free(ptr %p) #0 {
entry:
  call void @stla_lock()
  call void @stla_inner_free(ptr %p)
  call void @stla_unlock()
  ret void
}
define hidden ptr @realloc(ptr %p, i32 %bytes) #0 {
entry:
  call void @stla_lock()
  %r = call ptr @stla_inner_realloc(ptr %p, i32 %bytes)
  call void @stla_used(ptr %r, i32 %bytes)
  call void @stla_unlock()
  ret ptr %r
}
define hidden ptr @calloc(i32 %count, i32 %size) #0 {
entry:
  %c64 = zext i32 %count to i64
  %s64 = zext i32 %size to i64
  %tot = mul nuw i64 %c64, %s64
  %hi = icmp ugt i64 %tot, 2147483647
  br i1 %hi, label %none, label %go
go:
  %n = trunc i64 %tot to i32
  call void @stla_lock()
  %h = load i32, ptr @stla_high, align 4
  %p = call ptr @__blood_wasm_alloc(i32 %n, i32 16)
  call void @stla_unlock()
  %null = icmp eq ptr %p, null
  br i1 %null, label %none, label %got
got:
  %a = ptrtoint ptr %p to i32
  %used = icmp ugt i32 %h, %a
  br i1 %used, label %old, label %done
old:
  %d = sub i32 %h, %a
  %less = icmp ult i32 %d, %n
  %k = select i1 %less, i32 %d, i32 %n
  call void @llvm.memset.p0.i32(ptr nonnull align 16 %p, i8 0, i32 %k, i1 false)
  br label %done
done:
  ret ptr %p
none:
  ret ptr null
}
