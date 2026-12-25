(* The tree between OCaml's typed tree and the Blood text. It keeps the shape and the names of the source; what
   changes is that types are gone except for how a value is represented, modules are resolved, and each operation
   says what it can do. *)

(** How a value is held in a Blood variable. *)
type repr =
  | I  (** [int] and [char]: an [i64] that holds a 63-bit number *)
  | B  (** [bool] *)
  | F  (** [float]: an [f64] *)
  | U  (** [unit]: nothing at all *)
  | V  (** everything else: a word as OCaml stores it, a number with its lowest bit set or a reference *)

type var = {
  vid : int;
  vname : string;  (** as in the source *)
  vrepr : repr;
  mutable vmut : bool;  (** a [ref] that became a variable *)
  mutable bits : int;  (** its absolute value is below 2^bits *)
}

(** What an expression can do. Everything is false for an expression that can be moved around freely. *)
type eff = {
  gc : bool;  (** may allocate, so may collect *)
  fail : bool;  (** may raise *)
  rd : bool;  (** its value depends on something that can change *)
  wr : bool;  (** changes something *)
  os : bool;  (** may call the system *)
  vm : bool;  (** looks at the heap *)
}

let pure = { gc = false; fail = false; rd = false; wr = false; os = false; vm = false }
let any = { gc = true; fail = true; rd = true; wr = true; os = true; vm = true }
let join a b =
  { gc = a.gc || b.gc; fail = a.fail || b.fail; rd = a.rd || b.rd; wr = a.wr || b.wr; os = a.os || b.os; vm = a.vm || b.vm }

(** Data that exists before the program starts. *)
type const =
  | Cint of int
  | Cstr of string
  | Cblock of int * const list
  | Cfloat of string
  | Cint32 of int32
  | Cint64 of int64
  | Cnative of nativeint
  | Cfloats of string list
  | Cfn of fn  (** the closure of a function without free variables *)
  | Cexn of exn_def

and exn_def = { xname : string;  (** name in Blood *) xtext : string;  (** what [Printexc] shows *) xunit : string }

and fn = {
  fid : int;
  funit : string;
  fmod : string;  (** the module it is in, as a prefix for its name *)
  mutable fname : string;
  mutable params : var list;
  mutable body : exp;
  mutable ret : repr;
  mutable free : var list;  (** variables of the functions around it: they become parameters too *)
  mutable feff : eff;
  mutable tupled : int;  (** its only parameter is a tuple of so many parts, which are passed one by one *)
  mutable cvar : var;  (** holds its closure *)
  mutable valued : bool;  (** used as a value *)
  mutable code : int;  (** number of its closure's code *)
  floc : Location.t;
  mutable ftype : string;  (** for the comment above it *)
  mutable stub : bool;  (** made by the translator *)
  mutable live : bool;
  mutable named : bool;  (** defined by a [LetFun], so its closure has a variable *)
  mutable loops : bool;  (** calls itself as the last thing it does *)
  mutable deep : bool;  (** can call itself in another way *)
  mutable rooted : (int, unit) Hashtbl.t;  (** variables that the collector must see: they are used after something that may collect *)
  mutable group : group option;
}

(** Functions that call each other as the last thing they do, as often as they like. OCaml jumps then, so the stack does not
    grow; here such a function says what to call next, and [finish] does it. *)
and group = { members : fn list; finish : string  (** the name of the function that does these calls *) }

(** A toplevel value that is computed when the program starts. *)
and glob = { gname : string; gunit : string; mutable gslot : int; grepr : repr; mutable gused : bool }

and op = {
  name : string;
  text : string;  (** Blood code; [%0], [%1] ... stand for the operands *)
  prec : int;  (** how tightly the text binds, see [Emit] *)
  args : repr list;
  res : repr;
  oeff : eff;
}

and exp = { d : desc; r : repr; loc : Location.t; mutable ef : eff option;  (** remembered by [Analyze.eff] *) n : int  (** a number, see [Check] *) }

(** What a recursive value needs before it is complete. *)
and shape =
  | Computed  (** nothing: it is computed before the others, which can refer to it, and does not refer to them *)
  | Fields of int * int  (** a block with this tag and so many fields *)
  | Numbers of int  (** a block of so many numbers with a fraction *)
  | Either of int  (** an array of so many elements, which are such numbers or not *)
  | Closure of fn * bool  (** a value of this function, with its variables; false: OCaml needs no block of its own, since nothing is computed *)

and desc =
  | Var of var
  | Unit
  | Int of int
  | Char of char
  | Bool of bool
  | Float of string
  | Const of const
  | Named of string * exp  (** a toplevel constant: its name in Blood and its value *)
  | Glob of glob
  | FnVal of fn  (** a function as a value *)
  | Call of fn * exp list
  | Apply of exp * exp list  (** of an unknown function *)
  | Send of exp * string * exp list  (** a method *)
  | Op of op * exp list
  | Block of int * string * exp list  (** tag, name of the constructor if any, fields *)
  | List of exp list * exp  (** [a :: b :: rest] *)
  | Let of var * exp * exp
  | LetFun of fn list * exp
  | StandIn of shape  (** a new block that stands for a recursive value until it is complete, see [Lower.letrec] *)
  | Assign of var * exp
  | Seq of exp * exp
  | If of exp * exp * exp
  | And of exp * exp
  | Or of exp * exp
  | While of exp * exp
  | For of var * exp * exp * bool * exp  (** true: upwards *)
  | Cases of step list  (** runs the steps until one of them is [Done] *)
  | Try of exp * var * exp
  | Raise of exp
  | Test of exp * label list  (** whether a value has one of these constructors *)
  | Conv of exp  (** changes the representation *)
  | SetGlob of glob * exp
  | Methods of (string * exp) list  (** the block with the methods of a class, by name *)
  | Object of exp * string list  (** a new object: its methods, its instance variables *)
  | Ivar of exp * string
  | SetIvar of exp * string * exp
  | Trap of string  (** cannot happen *)

and step =
  | When of exp * step list  (** goes on after it if the condition is false, or if its steps end without a [Done] *)
  | Switch of exp * (label list * step list) list * bool  (** by the constructor of a value; true if no other constructor is possible *)
  | Attempt of var * exp * var * step list  (** runs an expression; if it raises, the steps for the exception *)
  | Bind of var * exp
  | Done of exp

and label = Lcon of string * int  (** a constructor: name in Blood, number *) | Lint of int | Lchar of char | Lvariant of string * int  (** of a polymorphic variant: name, hash *)

let counter = ref 0
let fresh () = incr counter; !counter
let var ?(mut = false) ?(bits = 63) vname vrepr = { vid = fresh (); vname; vrepr; vmut = mut; bits }

(** What was made while the typed tree was lowered. *)
let made : (int, exp) Hashtbl.t = Hashtbl.create 100000
let lowering = ref true

let mk ?(loc = Location.none) r d =
  let e = { d; r; loc; ef = None; n = fresh () } in
  (match d with Var _ | Glob _ | FnVal _ | Unit | Named _ -> () | _ when !lowering -> Hashtbl.replace made e.n e | _ -> ());
  e
let unit_ = mk U Unit
let int n = mk I (Int n)
let v_of x = mk ~loc:Location.none x.vrepr (if x.vrepr = U then Unit else Var x)

(* Whether evaluating it never comes back. *)
let rec diverges e =
  match e.d with
  | Raise _ | Trap _ -> true
  | Let (_, a, b) | Seq (a, b) -> diverges a || diverges b
  | LetFun (_, b) | Conv b -> diverges b
  | If (c, a, b) -> diverges c || (diverges a && diverges b)
  | _ -> false

(** Can be written again without doing anything twice. *)
let simple e =
  match e.d with
  | Var v -> not v.vmut
  | Int _ | Char _ | Bool _ | Unit | Const _ | Named _ | FnVal _ | Float _ -> true
  | _ -> false

(** Is told about a constant whose value nobody needs, see [Check]. *)
let dropped : (exp -> unit) ref = ref ignore

(** What [ignore] throws away. The function goes on after it, also if nothing comes. *)
let ignored : (int, unit) Hashtbl.t = Hashtbl.create 1000
let rec ignore_value e =
  match e.d with
  | Let (_, _, b) | Seq (_, b) | LetFun (_, b) -> ignore_value b
  | If (_, a, b) | Try (a, _, b) -> ignore_value a; ignore_value b
  | Cases l -> List.iter ignore_step l
  | Conv a -> ignore_value a
  | _ -> Hashtbl.replace ignored e.n ()
and ignore_step = function
  | Done e -> ignore_value e
  | When (_, l) | Attempt (_, _, _, l) -> List.iter ignore_step l
  | Switch (_, arms, _) -> List.iter (fun (_, l) -> List.iter ignore_step l) arms
  | Bind _ -> ()

(** Changes how a value is held. *)
let rec coerce r e =
  if e.r = r then e
  else
    let e = { e with ef = None } in
    match e.d, r with
    | (Raise _ | Trap _), _ -> { e with r }
    | Unit, V -> { e with r; d = Const (Cint 0) }
    | Int n, V -> { e with r; d = Const (Cint n) }
    | Bool b, V -> { e with r; d = Const (Cint (if b then 1 else 0)) }
    | Const (Cint n), I -> { e with r; d = Int n }
    | Const (Cint n), B -> { e with r; d = Bool (n <> 0) }
    | Const (Cint _), U -> !dropped e; { e with r; d = Unit }
    | Conv x, _ when x.r = r -> x
    | Seq (a, b), _ -> { e with r; d = Seq (a, coerce r b) }
    | Let (v, a, b), _ -> { e with r; d = Let (v, a, coerce r b) }
    | LetFun (f, b), _ -> { e with r; d = LetFun (f, coerce r b) }
    | If (c, a, b), _ -> { e with r; d = If (c, coerce r a, coerce r b) }
    | Cases l, _ -> { e with r; d = Cases (coerce_steps r l) }
    | Try (a, x, b), _ -> { e with r; d = Try (coerce r a, x, coerce r b) }
    | _, V when e.r = U -> { e with r; d = Seq (e, mk V (Const (Cint 0))) }
    | _, I when e.r = U -> { e with r; d = Seq (e, mk I (Int 0)) }
    | _, U -> { e with r; d = Seq (e, mk U Unit) } (* a type that turned out to be unit *)
    | _ -> { e with r; d = Conv e }

and coerce_steps r l =
  List.map
    (function
      | When (c, l) -> When (c, coerce_steps r l)
      | Switch (e, arms, c) -> Switch (e, List.map (fun (k, l) -> k, coerce_steps r l) arms, c)
      | Attempt (v, e, x, l) -> Attempt (v, e, x, coerce_steps r l)
      | Bind _ as b -> b
      | Done e -> Done (coerce r e))
    l

(** Rebuilds a tree from its leaves up. *)
let rec map f e =
  let g = map f in
  let d =
    match e.d with
    | (Var _ | Unit | Int _ | Char _ | Bool _ | Float _ | Const _ | Glob _ | FnVal _ | Trap _ | StandIn _ | Named _) as d -> d
    | Call (x, l) -> Call (x, List.map g l)
    | Op (o, l) -> Op (o, List.map g l)
    | Block (t, n, l) -> Block (t, n, List.map g l)
    | Apply (a, l) -> Apply (g a, List.map g l)
    | Send (a, n, l) -> Send (g a, n, List.map g l)
    | List (l, a) -> List (List.map g l, g a)
    | Let (v, a, b) -> Let (v, g a, g b)
    | Seq (a, b) -> Seq (g a, g b)
    | And (a, b) -> And (g a, g b)
    | Or (a, b) -> Or (g a, g b)
    | While (a, b) -> While (g a, g b)
    | Try (a, v, b) -> Try (g a, v, g b)
    | LetFun (l, a) -> LetFun (l, g a)
    | Assign (v, a) -> Assign (v, g a)
    | Raise a -> Raise (g a)
    | Conv a -> Conv (g a)
    | SetGlob (x, a) -> SetGlob (x, g a)
    | Test (a, l) -> Test (g a, l)
    | If (a, b, c) -> If (g a, g b, g c)
    | For (v, a, b, u, c) -> For (v, g a, g b, u, g c)
    | Cases l -> Cases (map_steps f l)
    | Methods l -> Methods (List.map (fun (n, a) -> n, g a) l)
    | Object (a, l) -> Object (g a, l)
    | Ivar (a, n) -> Ivar (g a, n)
    | SetIvar (a, n, b) -> SetIvar (g a, n, g b)
  in
  f { e with d; ef = None }

and map_steps f l =
  let g = map f in
  List.map
    (function
      | When (c, l) -> When (g c, map_steps f l)
      | Switch (e, arms, k) -> Switch (g e, List.map (fun (ls, l) -> ls, map_steps f l) arms, k)
      | Attempt (v, e, x, l) -> Attempt (v, g e, x, map_steps f l)
      | Bind (v, a) -> Bind (v, g a)
      | Done e -> Done (g e))
    l

(** How many words the block of a stand-in has. The variables that a function takes along are known when all changes are done. *)
let words = function Computed -> invalid_arg "words" | Fields (_, n) | Numbers n | Either n -> n | Closure (f, _) -> 1 + List.length f.free
