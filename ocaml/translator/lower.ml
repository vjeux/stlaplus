(* From OCaml's typed tree to [Ir]. Modules, labels, patterns and types are dealt with here. The order in which things
   happen is the one of the native compiler: operands from right to left, then the operation. *)

open Asttypes
open Types
open Data_types
open Typedtree
open Ir

(* ---------------------------------------------------------------- what names stand for *)

type value =
  | Val of exp  (** can be written any number of times *)
  | Fun of fn
  | Ext of Primitive.description

type modul = {
  prefix : string;  (** what its names start with in Blood *)
  vals : (string, value) Hashtbl.t;
  mods : (string, modval) Hashtbl.t;
  exts : (string, exp) Hashtbl.t;  (** exceptions and other extension constructors *)
  classes : (string, cls) Hashtbl.t;
}

and modval =
  | Struct of modul  (** its parts are known *)
  | Dyn of exp * layout option  (** a block; its fields are as its type says unless there is a layout *)
  | Later of (unit -> modval)  (** another compilation unit, needed or not *)
  | Fct of functor_  (** a functor whose parameters are blocks *)

(** The signature that tells the order of the fields in a block, and the environment for its names. *)
and layout = { lenv : Env.t; lsg : Types.signature }

and functor_ = { code_ : fn; takes : layout option list;  (** of the parameters *) gives : layout option }

and cls = {
  meths : (string * exp) list;  (** all methods with what they are in the end, inherited ones too *)
  ivars : string list;  (** instance variables, inherited ones too *)
  init : fn option;  (** gives the variables of an object their first values *)
  make : fn option;  (** [new]; a virtual class has none *)
  plain : bool;  (** no parameters *)
}

let new_modul prefix = { prefix; vals = Hashtbl.create 50; mods = Hashtbl.create 5; exts = Hashtbl.create 5; classes = Hashtbl.create 5 }

(** The compilation units that were read, by their full name. *)
let units : (string, modul) Hashtbl.t = Hashtbl.create 200

type item =
  | Function of fn
  | Global of glob * exp
  | Constant of string * exp
  | Effect of string * exp
  | Exn of exn_def
  | Slots of glob list  (** toplevel values that some [Effect] sets *)
  | Lines of string list  (** Blood code as it is, for types *)

type entry = { fns : fn list;  (** functions inside of it *) item : item; at : Location.t }

type st = {
  src : Load.source;
  ivals : (string, value) Hashtbl.t;  (** by identifier *)
  imods : (string, modval) Hashtbl.t;
  iexts : (string, exp) Hashtbl.t;
  iclasses : (string, cls) Hashtbl.t;
  smeths : (string, string) Hashtbl.t;  (** methods of the object itself, by identifier *)
  ameths : (string, exp) Hashtbl.t;  (** methods of an ancestor *)
  svars : (string, string) Hashtbl.t;  (** instance variables *)
  mutable entries : entry list;
  mutable pending : fn list;
  tpaths : (string, string list) Hashtbl.t;  (** the modules that a type is in, and its name *)
  used : (string, unit) Hashtbl.t;  (** names taken in Blood *)
  later : (string, int) Hashtbl.t;  (** how many definitions of a name are still to come *)
}

type cx = {
  prefix : string;  (** of the module *)
  owner : string;  (** of the definition we are in *)
  static : bool;
  path : Path.t option;  (** what the compiler calls the module, in the names of exceptions; it has no name inside of an expression *)
}

let inside cx id = { cx with path = Option.bind id (fun id -> Option.map (fun p -> Path.Pdot (p, Ident.name id)) cx.path) }
let nowhere cx = { cx with path = None }

(** Takes the namespace off a name of this unit. *)
let local_ : (string -> string) ref = ref Fun.id

let bug loc s =
  let p = loc.Location.loc_start in
  failwith (Printf.sprintf "%s:%d: %s" p.Lexing.pos_fname p.Lexing.pos_lnum s)

(** Places that the translator does not take although it could go on: the reason is not that it does not know them, but that OCaml's
    native compiler does not always do there what the source says. All of them are named before it stops, see [stop_if_refused]. *)
let refused : string list ref = ref []
let refuse loc s = let p = loc.Location.loc_start in refused := Printf.sprintf "%s:%d: %s" p.Lexing.pos_fname p.Lexing.pos_lnum s :: !refused

let stop_if_refused () =
  match List.sort_uniq compare !refused with
  | [] -> ()
  | l -> List.iter prerr_endline l; failwith (Printf.sprintf "%d places are refused" (List.length l))

let key = Ident.unique_name

let fresh_name st prefix name =
  let full = prefix ^ "." ^ name in
  if not (Hashtbl.mem st.used full) then (Hashtbl.replace st.used full (); name)
  else
    let base = if name <> "" && name.[String.length name - 1] >= '0' && name.[String.length name - 1] <= '9' then name ^ "_" else name in
    let rec go n =
      let t = base ^ string_of_int n in
      if Hashtbl.mem st.used (prefix ^ "." ^ t) then go (n + 1) else (Hashtbl.replace st.used (prefix ^ "." ^ t) (); t)
    in
    go 2

(** The name of a toplevel definition. If the same name is defined again further down, this one gets a number. *)
let toplevel_name st prefix name =
  let b = Names.ident name in
  let k = prefix ^ "." ^ name in
  let n = try Hashtbl.find st.later k with Not_found -> 1 in
  Hashtbl.replace st.later k (n - 1);
  if n > 1 then fresh_name st prefix (b ^ "_" ^ string_of_int (n - 1)) else fresh_name st prefix b

(** Modules whose calls at the toplevel of a module are left out, and how many there were. *)
let left_out : (string, int ref) Hashtbl.t = Hashtbl.create 5

let is_left_out it =
  let rec head p = match p with Path.Pident id -> Ident.name id | Path.Pdot (p, _) -> head p | _ -> "" in
  let rec calls e = match e.exp_desc with Texp_apply (f, _) -> calls f | Texp_ident (p, _, _) -> Hashtbl.find_opt left_out (head p) | _ -> None in
  let rec is_unit p = match p.pat_desc with Tpat_construct (_, { cstr_name = "()"; _ }, _, _) -> true | Tpat_alias (p, _, _, _, _) -> is_unit p | _ -> false in
  let e = match it.str_desc with Tstr_eval (e, _) -> Some e | Tstr_value (Nonrecursive, [ { vb_pat; vb_expr; _ } ]) when is_unit vb_pat -> Some vb_expr | _ -> None in
  match Option.bind e calls with Some n -> incr n; Check.leave it; true | None -> false

(* ---------------------------------------------------------------- types *)

let repr_of env ty =
  let env = Load.env env in
  match
    let ty = Ctype.maybe_instance_poly ty in
    get_desc (match get_desc ty with Tconstr _ -> (try Ctype.expand_head_opt env ty with Not_found | Ctype.Cannot_expand -> ty) | _ -> ty)
  with
  | Tconstr (p, _, _) ->
      if Path.same p Predef.path_int || Path.same p Predef.path_char then I
      else if Path.same p Predef.path_bool then B
      else if Path.same p Predef.path_float then F
      else if Path.same p Predef.path_unit then U
      else V
  | _ -> V
  | exception _ -> V

let is_immediate env ty = let env = Load.env env in try Typeopt.maybe_pointer_type env ty = Lambda.Immediate with Not_found | Ctype.Cannot_expand -> false
let base_type env ty p = let env = Load.env env in try Typeopt.is_base_type env ty p with Not_found | Ctype.Cannot_expand -> false
let array_kind env ty = let env = Load.env env in try Typeopt.array_type_kind env ty with Not_found | Ctype.Cannot_expand -> Lambda.Pgenarray

let rec signature_of env mty =
  let env = Load.env env in
  match (try Mtype.scrape env mty with Not_found -> mty) with
  | Mty_signature sg -> Some sg
  | Mty_alias p -> (try signature_of env (Env.find_module p env).md_type with Not_found -> None)
  | _ -> None

(** The parts of a module that exist when the program runs, in the order of their fields. *)
let runtime_parts sg =
  List.filter_map
    (function
      | Sig_value (_, { val_kind = Val_prim _; _ }, _) | Sig_type _ | Sig_modtype _ | Sig_class_type _ | Sig_module (_, Mp_absent, _, _, _) -> None
      | Sig_value (id, d, _) -> Some (`Val, Ident.name id, Some (`V d))
      | Sig_typext (id, _, _, _) -> Some (`Ext, Ident.name id, None)
      | Sig_module (id, Mp_present, md, _, _) -> Some (`Mod, Ident.name id, Some (`M md))
      | Sig_class (id, _, _, _) -> Some (`Class, Ident.name id, None))
    sg

let position kind name sg =
  let rec go i = function
    | [] -> raise Not_found
    | (k, n, _) :: l -> if k = kind && n = name then i else go (i + 1) l
  in
  go 0 (runtime_parts sg)

(* ---------------------------------------------------------------- constructors and labels *)

(* A label or constructor is known by the number that the compiler gave to its declaration. The interface of a unit has
   declarations of its own; one of those stands for the declaration at the same place in the implementation. *)

let rec type_name = function
  | Path.Pident id -> Ident.name id
  | Path.Pdot (_, s) -> s
  | Path.Papply (_, p) -> type_name p
  | Path.Pextra_ty (p, Path.Pcstr_ty c) -> type_name p ^ "." ^ c
  | Path.Pextra_ty (p, Path.Pext_ty) -> type_name p

type place = string * string list * string  (** compilation unit, modules and type, name of the label or constructor *)

(** Blood constants for labels and constructors with their values. *)
let by_uid : (Shape.Uid.t, string * int) Hashtbl.t = Hashtbl.create 2000
let by_place : (place, string * int) Hashtbl.t = Hashtbl.create 2000

(** Modules that are another module, or include it: the types in them may be declared there. *)
let same_as : (string * string list, string * string list) Hashtbl.t = Hashtbl.create 200

(** The constant for a place in the interface of a unit. *)
let rec at_place depth (unit_, path, name) =
  match Hashtbl.find_opt by_place (unit_, path, name) with
  | Some x -> Some x
  | None when depth = 0 -> None
  | None ->
      (* The longest beginning of the path that is another module. *)
      let rec go before after =
        let l = Hashtbl.find_all same_as (unit_, List.rev before) in
        match List.find_map (fun (u, p) -> at_place (depth - 1) (u, p @ after, name)) l with
        | Some x -> Some x
        | None -> ( match before with [] -> None | m :: r -> go r (m :: after))
      in
      go (List.rev path) []

(** Where the declarations of the interfaces are. *)
let places : (Shape.Uid.t, place) Hashtbl.t = Hashtbl.create 2000

(** The labels and constructors of a type: the path to it, name, number of the declaration, value. *)
let parts_of_type path (k : type_decl_kind) =
  let labels path l = List.mapi (fun i (l : Types.label_declaration) -> path, Ident.name l.ld_id, l.ld_uid, i) l in
  match k with
  | Type_record (l, (Record_regular | Record_float)) -> labels path l
  | Type_variant (l, Variant_regular) ->
      let k = ref 0 and b = ref 0 in
      let next r = let n = !r in incr r; n in
      List.concat_map
        (fun (c : Types.constructor_declaration) ->
          let n = Ident.name c.cd_id in
          match c.cd_args with
          | Cstr_tuple [] -> [ path, n, c.cd_uid, (2 * next k) + 1 ]
          | Cstr_tuple _ -> [ path, n, c.cd_uid, 2 * next b ]
          | Cstr_record l -> (path, n, c.cd_uid, 2 * next b) :: labels (path @ [ n ]) l)
        l
  | _ -> []

let read_places =
  let seen = Hashtbl.create 100 in
  fun unit_ ->
    if not (Hashtbl.mem seen unit_) then begin
      Hashtbl.replace seen unit_ ();
      let rec walk path sg =
        List.iter
          (function
            | Sig_type (id, d, _, _) -> List.iter (fun (p, n, u, _) -> Hashtbl.replace places u (unit_, p, n)) (parts_of_type (path @ [ Ident.name id ]) d.type_kind)
            | Sig_module (id, _, md, _, _) -> modtype (path @ [ Ident.name id ]) md.md_type
            | Sig_modtype (id, { mtd_type = Some t; _ }, _) -> modtype (path @ [ Ident.name id ]) t
            | _ -> ())
          sg
      and modtype path = function Mty_signature sg -> walk path sg | Mty_functor (_, t) -> modtype path t | _ -> () in
      match Env.find_module (Path.Pident (Ident.create_persistent unit_)) Env.empty with
      | md -> modtype [] md.md_type
      | exception Not_found -> ()
    end

exception Unknown_module of string

(** Whether a unit that was not read yet can be. *)
let can_load : (string -> bool) ref = ref (fun _ -> false)

(** Labels and constructors for which there is no constant, for the report. *)
let unnamed : (string, int ref) Hashtbl.t = Hashtbl.create 100

(** The constant for a label or constructor. Its value must be the one that the compiler uses. *)
let constant_of uid name value =
  let found =
    match Hashtbl.find_opt by_uid uid with
    | Some x -> Some x
    | None -> (
        (match uid with
        | Shape.Uid.Item { comp_unit = u; _ } | Shape.Uid.Local_opaque_item { comp_unit = u; _ } ->
            if (not (Hashtbl.mem units u)) && !can_load u then raise (Unknown_module u);
            read_places u
        | _ -> ());
        Option.bind (Hashtbl.find_opt places uid) (at_place 10))
  in
  match found with
  | Some (n, v) when v = value -> Some n
  | Some (n, v) -> failwith (Printf.sprintf "%s is %d, but %s has the value %d" n v name value)
  | None ->
      if (match uid with Shape.Uid.Predef _ -> false | _ -> true) then
      (match Hashtbl.find_opt unnamed name with Some n -> incr n | None -> Hashtbl.replace unnamed name (ref 1));
      None

let label_name l = Option.value ~default:(string_of_int l.lbl_pos) (constant_of l.lbl_uid l.lbl_name l.lbl_pos)

let is_type c path = match get_desc c.cstr_res with Tconstr (p, _, _) -> Path.same p path | _ -> false

(** Lists, and types that look the same. *)
let is_list c = c.cstr_consts = 1 && c.cstr_nonconsts = 1 && ((c.cstr_name = "[]" && c.cstr_tag = Cstr_constant 0) || (c.cstr_name = "::" && c.cstr_tag = Cstr_block 0))

let con_name c =
  if is_list c || is_type c Predef.path_option then c.cstr_name
  else match c.cstr_tag with
    | Cstr_constant n -> Option.value ~default:"" (constant_of c.cstr_uid c.cstr_name ((2 * n) + 1))
    | Cstr_block n -> Option.value ~default:"" (constant_of c.cstr_uid c.cstr_name (2 * n))
    | _ -> ""

(** Number of a constructor: twice the tag of a block, or the value of a constant one. *)
let con_label c =
  match c.cstr_tag with
  | Cstr_constant n -> Lcon (con_name c, (2 * n) + 1)
  | Cstr_block n -> Lcon (con_name c, 2 * n)
  | _ -> Lcon ("", -1)

let constant_con ?loc c n =
  if is_type c Predef.path_bool then mk ?loc B (Bool (n = 1))
  else if is_type c Predef.path_unit then mk ?loc U Unit
  else
    let name = con_name c in
    let e = mk ?loc V (Const (Cint n)) in
    if name <> "" then Check.excuse "have a name" e;
    match name with "" -> e | "[]" -> mk ?loc V (Named ("NIL", e)) | "None" -> mk ?loc V (Named ("NONE", e)) | _ -> mk ?loc V (Named ("V.con(" ^ name ^ ")", e))

let rec as_const e =
  match e.d with
  | Const c -> Some c
  | Int n -> Some (Cint n)
  | Char c -> Some (Cint (Char.code c))
  | Bool b -> Some (Cint (if b then 1 else 0))
  | Unit -> Some (Cint 0)
  | Float s -> Some (Cfloat s)
  | Conv x -> as_const x
  | Named (_, x) -> (match x.d with Const (Cint _) -> as_const x | _ -> None)
  | _ -> None

let consts l =
  if List.for_all (fun e -> as_const e <> None) l then begin
    List.iter (fun e -> Check.excuse "are parts of a larger constant" e; Check.excuse_node "are parts of a larger constant" e) l;
    Some (List.map (fun e -> Option.get (as_const e)) l)
  end
  else None

let block ?loc ?(mut = false) ?(name = "") tag args =
  let args = List.map (coerce V) args in
  match if mut then None else consts args with
  | Some l when l <> [] -> mk ?loc V (Const (Cblock (tag, l)))
  | _ -> mk ?loc V (Block (tag, name, args))

(* ---------------------------------------------------------------- modules *)

(** Which units refer to values of which others: the first is the unit that is being read. *)
let refers : (string, string) Hashtbl.t = Hashtbl.create 2000
let current = ref ""

let unit_module name =
  if not (List.mem name (Hashtbl.find_all refers !current)) then Hashtbl.add refers !current name;
  match Hashtbl.find_opt units name with
  | Some m -> Struct m
  | None -> raise (Unknown_module name)

let rec force_module = function Later f -> force_module (f ()) | m -> m

let rec resolve_module st env (p : Path.t) : modval = force_module (resolve_module0 st env p)

and resolve_module0 st env (p : Path.t) : modval =
  match p with
  | Path.Pident id when Ident.global id -> unit_module (Ident.name id)
  | Path.Pident id -> (
      match Hashtbl.find_opt st.imods (key id), Hashtbl.find_opt st.ivals (key id) with
      | Some m, _ -> m
      | None, Some (Val e) -> Dyn (e, None) (* a pattern (module X) binds a value and a module *)
      | None, _ -> raise (Unknown_module (key id)))
  | Path.Pdot (q, s) -> (
      match resolve_module st env q with
      | Struct m -> (try Hashtbl.find m.mods s with Not_found -> raise (Unknown_module (Path.name p)))
      | Dyn (e, Some l) -> dyn_part l e s
      | Dyn (e, None) -> (
          let env = Load.env env in
          match (Env.find_module p env).md_type with
          | Mty_alias t -> resolve_module st env t
          | _ -> (
              match signature_of env (Env.find_module q env).md_type with
              | Some sg -> Dyn (Prims.field (position `Mod s sg) e, None)
              | None -> raise (Unknown_module (Path.name p))))
      | Fct _ | Later _ -> raise (Unknown_module (Path.name p)))
  | _ -> raise (Unknown_module (Path.name p))

(** A module inside of a block with a known layout. *)
and dyn_part l e s =
  let md = List.find_map (function Sig_module (id, _, (md : Types.module_declaration), _, _) when Ident.name id = s -> Some md | _ -> None) l.lsg in
  let env = Env.add_signature l.lsg l.lenv in
  Dyn (Prims.field (position `Mod s l.lsg) e, Option.bind md (fun md -> layout_of env md.md_type))

and layout_of env mty = Option.map (fun sg -> { lenv = Load.env env; lsg = sg }) (signature_of env mty)

let member st env kind q s =
  let env = Load.env env in
  match signature_of env (Env.find_module q env).md_type with
  | Some sg -> ( try position kind s sg with Not_found -> raise (Unknown_module (Path.name q ^ "." ^ s)))
  | None -> raise (Unknown_module (Path.name q))

let resolve_value st env (p : Path.t) : value =
  match p with
  | Path.Pident id -> (try Hashtbl.find st.ivals (key id) with Not_found -> failwith ("unbound " ^ key id))
  | Path.Pdot (q, s) -> (
      match resolve_module st env q with
      | Struct m -> ( try Hashtbl.find m.vals s with Not_found -> failwith ("unbound " ^ Path.name p))
      | Dyn (e, Some l) -> Val (Prims.field (position `Val s l.lsg) e)
      | Dyn (e, None) -> Val (Prims.field (member st env `Val q s) e)
      | Fct _ | Later _ -> failwith "value of a functor")
  | _ -> failwith "path of a value"

let resolve_class st env (p : Path.t) : cls =
  match p with
  | Path.Pident id -> (try Hashtbl.find st.iclasses (key id) with Not_found -> failwith ("unbound class " ^ key id))
  | Path.Pdot (q, s) -> (
      match resolve_module st env q with
      | Struct m -> ( try Hashtbl.find m.classes s with Not_found -> failwith ("unbound class " ^ Path.name p))
      | _ -> failwith ("class of an unknown module: " ^ Path.name p))
  | _ -> failwith "path of a class"

let predef_exns =
  [ "Match_failure"; "Out_of_memory"; "Invalid_argument"; "Failure"; "Not_found"; "Sys_error"; "End_of_file"; "Division_by_zero"; "Stack_overflow"; "Sys_blocked_io"; "Assert_failure"; "Undefined_recursive_module" ]

let resolve_ext st env (p : Path.t) : exp =
  match p with
  | Path.Pident id when Ident.is_predef id -> mk V (Named (Ident.name id, mk V Unit))
  | Path.Pident id -> (try Hashtbl.find st.iexts (key id) with Not_found -> failwith ("unbound constructor " ^ key id))
  | Path.Pdot (q, s) -> (
      match resolve_module st env q with
      | Struct m -> ( try Hashtbl.find m.exts s with Not_found -> failwith ("unbound constructor " ^ Path.name p))
      | Dyn (e, Some l) -> Prims.field (position `Ext s l.lsg) e
      | Dyn (e, None) -> Prims.field (member st env `Ext q s) e
      | Fct _ | Later _ -> failwith "constructor of a functor")
  | _ -> failwith "path of a constructor"

let predef_exn name = mk V (Named (name, mk V Unit))

(* ---------------------------------------------------------------- functions *)

let dummy = mk V Unit

let new_fn st cx ?(stub = false) name loc =
  let fname = cx.prefix ^ "." ^ name in
  ignore st;
  {
    fid = fresh (); funit = st.src.Load.short; fmod = cx.prefix; fname; params = []; body = dummy; ret = V; free = []; feff = pure; tupled = 0;
    cvar = var name V; valued = false; code = -1; floc = loc; ftype = ""; stub; live = false; named = false; loops = false; deep = false; rooted = Hashtbl.create 1; group = None;
  }

let finish st f = st.pending <- f :: st.pending
let add st at item = st.entries <- { fns = List.rev st.pending; item; at } :: st.entries; st.pending <- []

let type_text env ty =
  try
    let env = Load.env env in
    let s = Printtyp.wrap_printing_env ~error:true env (fun () -> Format.asprintf "%a" Printtyp.type_scheme ty) in
    let s = String.concat " " (List.filter (( <> ) "") (String.split_on_char ' ' (String.map (fun c -> if c = '\n' then ' ' else c) s))) in
    Text.without [ "Dune__exe."; "Stdlib." ] s
  with _ -> ""

(* ---------------------------------------------------------------- patterns *)

let force_ : (st -> exp -> exp) ref = ref (fun _ _ -> assert false)

(** A variable of a pattern: where its value is, and its type. *)
type bound = { id : Ident.t; from : exp; benv : Env.t; bty : type_expr }

(** What is left to check of one row of a match. *)
type row = {
  todo : (exp * pattern) list;
  binds : bound list;
  guarded : bool;
  rhs : bound list -> step list;
}

let bound id a p = { id; from = a; benv = p.pat_env; bty = p.pat_type }

let rec skip_alias p acc a =
  match p.pat_desc with
  | Tpat_var (id, _, _) -> Check.see_pat p; None, bound id a p :: acc
  | Tpat_alias (q, id, _, _, _) -> Check.see_pat p; skip_alias q (bound id a p :: acc) a
  | Tpat_any ->
      Check.see_pat p;
      (* Nobody needs this part of the value. *)
      (match a.d with Op (_, [ _ ]) -> Check.excuse_unused a | _ -> ());
      None, acc
  | _ -> Some p, acc

let single c = match c.cstr_tag with Cstr_extension _ -> false | _ -> c.cstr_consts + c.cstr_nonconsts = 1

let rec irrefutable p =
  match p.pat_desc with
  | Tpat_any | Tpat_var _ -> true
  | Tpat_alias (p, _, _, _, _) -> irrefutable p
  | Tpat_tuple l -> List.for_all (fun (_, p) -> irrefutable p) l
  | Tpat_record (l, _) -> List.for_all (fun (_, _, p) -> irrefutable p) l
  | Tpat_construct (_, c, l, _) -> single c && List.for_all irrefutable l
  | Tpat_or (a, _, _) -> irrefutable a
  | _ -> false

(** Whether a pattern fits every value, because one of its alternatives does. *)
let rec always_fits p = match p.pat_desc with Tpat_or (a, b, _) -> always_fits a || always_fits b | _ -> irrefutable p

(** The alternatives of a pattern, up to the first one that always fits. *)
let rec alternatives p =
  match p.pat_desc with
  | Tpat_or (a, b, _) ->
      Check.see_pat p;
      let l = alternatives a in
      if List.exists irrefutable l then (Check.leave_pat b; l) else l @ alternatives b
  | _ -> [ p ]

let label_field l a =
  match l.lbl_repres with
  | Record_unboxed _ -> a
  | Record_float -> Prims.app (Prims.op ~eff:Prims.reads "ffield" (Printf.sprintf "vm.fget(%%0, %d)" l.lbl_pos) [ V ] F) [ a ]
  | Record_extension _ -> Prims.field ~mut:(l.lbl_mut = Mutable) (l.lbl_pos + 1) a
  | Record_regular | Record_inlined _ -> Prims.field ~mut:(l.lbl_mut = Mutable) ~name:(label_name l) l.lbl_pos a

let con_args c a l =
  match c.cstr_tag, l with
  | Cstr_unboxed, [ p ] -> [ a, p ]
  | _ when c.cstr_inlined <> None -> List.map (fun p -> a, p) l
  | Cstr_extension _, _ -> List.mapi (fun i p -> Prims.field (i + 1) a, p) l
  | _ -> List.mapi (fun i p -> Prims.field i a, p) l

(** Splits patterns that always match into their parts, and collects variables. *)
let rec open_row todo binds =
  match todo with
  | [] -> [], binds
  | (a, p) :: rest -> (
      let q, bs = skip_alias p [] a in
      let binds = bs @ binds in
      match q with
      | None -> open_row rest binds
      | Some q -> (
          match q.pat_desc with
          | Tpat_tuple l -> Check.see_pat q; open_row (List.mapi (fun i (_, p) -> Prims.field i a, p) l @ rest) binds
          | Tpat_record (l, _) -> Check.see_pat q; open_row (List.map (fun (_, l, p) -> label_field l a, p) l @ rest) binds
          | Tpat_construct (_, c, l, _) when single c -> Check.see_pat q; open_row (con_args c a l @ rest) binds
          | Tpat_or (x, y, _) when irrefutable x -> Check.see_pat q; Check.leave_pat y; open_row ((a, x) :: rest) binds
          | _ ->
              let rest, binds = open_row rest binds in
              (a, q) :: rest, binds))

(** Whether one does not notice that a pattern is looked at: it always fits, and reads nothing that can change. *)
let rec quiet p =
  match p.pat_desc with
  | Tpat_any | Tpat_var _ -> true
  | Tpat_alias (p, _, _, _, _) -> quiet p
  | Tpat_tuple l -> List.for_all (fun (_, p) -> quiet p) l
  | Tpat_record (l, _) -> List.for_all (fun (_, l, p) -> l.lbl_mut = Immutable && quiet p) l
  | Tpat_construct (_, c, l, _) -> single c && List.for_all quiet l
  | _ -> false

let rec same_access a b =
  a == b ||
  match a.d, b.d with
  | (Unit | Int _ | Char _ | Bool _ | Float _), _ -> a.d = b.d
  | Var x, Var y -> x == y
  | Op (o, l), Op (p, m) -> o.text = p.text && List.length l = List.length m && List.for_all2 same_access l m
  | Glob x, Glob y -> x == y
  | Const x, Const y -> x = y
  | Conv x, Conv y -> a.r = b.r && same_access x y
  | Named (x, _), Named (y, _) -> x = y
  | _ -> false

let variants : (string, int) Hashtbl.t = Hashtbl.create 50
let variant_number n = Hashtbl.replace variants (Names.ident n) (Btype.hash_variant n); Btype.hash_variant n
let variant_label n = Lvariant (Names.ident n, variant_number n)

let all_any l = List.for_all (fun p -> match p.pat_desc with Tpat_any -> true | _ -> false) l

(** The constructors that a pattern stands for, if that is all it says. *)
let rec labels p =
  match p.pat_desc with
  | Tpat_construct (_, c, l, _) when all_any l -> ( match c.cstr_tag with Cstr_constant _ | Cstr_block _ -> Some [ con_label c ] | _ -> None)
  | Tpat_constant (Const_int n) -> Some [ Lint n ]
  | Tpat_constant (Const_char c) -> Some [ Lchar c ]
  | Tpat_variant (n, None, _) -> Some [ variant_label n ]
  | Tpat_variant (n, Some p, _) when all_any [ p ] -> Some [ variant_label n ]
  | Tpat_or (a, b, _) -> ( match labels a, labels b with Some x, Some y -> Some (x @ List.filter (fun k -> not (List.mem k x)) y) | _ -> None)
  | _ -> None

(** How many constructors the type has, to know when all were seen. *)
let rec constructors p =
  match p.pat_desc with
  | Tpat_construct (_, c, _, _) -> c.cstr_consts + c.cstr_nonconsts
  | Tpat_or (a, _, _) -> constructors a
  | _ -> max_int

let str_const s = mk V (Const (Cstr s))
let test a ls = mk ~loc:a.loc B (Test (a, ls))

let raise_match_failure loc =
  let p = loc.Location.loc_start in
  let fname, line, char = Location.get_pos_info p in
  mk ~loc V (Raise (block 0 [ predef_exn "Match_failure"; mk V (Const (Cblock (0, [ Cstr fname; Cint line; Cint char ]))) ]))

let raise_assert_failure loc =
  let fname, line, char = Location.get_pos_info loc.Location.loc_start in
  mk ~loc V (Raise (block 0 [ predef_exn "Assert_failure"; mk V (Const (Cblock (0, [ Cstr fname; Cint line; Cint char ]))) ]))

let str_equal a s =
  if String.for_all (fun c -> (c >= ' ' && c < '\127') || c = '\n' || c = '\t') s then begin
    let text = Printf.sprintf "vm.is(%%0, %s)" (Text.quote s) in
    Hashtbl.replace Probe.literals text s;
    Prims.app (Prims.op ~eff:Prims.looks "is" text [ V ] B) [ a ]
  end
  else Prims.app (Prims.op ~eff:Prims.looks "streq" "vm.str_equal(%0, %1)" [ V; V ] B) [ a; str_const s ]

(** The test for a constant that is no number. *)
let const_test a = function
  | Const_int n -> test a [ Lint n ]
  | Const_char c -> test a [ Lchar c ]
  | Const_string (s, _, _) -> str_equal a s
  | Const_float s -> Prims.app (Prims.op ~prec:1 "%eqfloat" "%0 == %1" [ F; F ] B) [ a; mk F (Float s) ]
  | Const_int32 n -> Prims.app (Prims.op ~prec:1 ~eff:Prims.looks "eqboxed" "%0.j(vm) == %1.j(vm)" [ V; V ] B) [ a; mk V (Const (Cint32 n)) ]
  | Const_int64 n -> Prims.app (Prims.op ~prec:1 ~eff:Prims.looks "eqboxed" "%0.j(vm) == %1.j(vm)" [ V; V ] B) [ a; mk V (Const (Cint64 n)) ]
  | Const_nativeint n -> Prims.app (Prims.op ~prec:1 ~eff:Prims.looks "eqboxed" "%0.j(vm) == %1.j(vm)" [ V; V ] B) [ a; mk V (Const (Cnative n)) ]

let typed_as a env ty =
  let r = repr_of env ty in
  if r = U then a else coerce r a

let typed a p = typed_as a p.pat_env p.pat_type

let array_part env ty i a =
  match array_kind env ty with
  | Lambda.Pfloatarray -> Prims.app (Prims.op ~eff:Prims.reads "ffield" (Printf.sprintf "vm.fget(%%0, %d)" i) [ V ] F) [ a ]
  | Lambda.Pgenarray -> Prims.app (Prims.op ~eff:{ Prims.reads with gc = true } "part" (Printf.sprintf "vm.aget_u(%%0, %d, sp)" i) [ V ] V) [ a ]
  | _ -> Prims.field ~mut:true i a

(** The whole test of a pattern as one condition. *)
let rec cond st env a p =
  Check.see_pat p;
  match p.pat_desc with
  | Tpat_any | Tpat_var _ -> []
  | Tpat_alias (p, _, _, _, _) -> cond st env a p
  | Tpat_tuple l -> List.concat (List.mapi (fun i (_, p) -> cond st env (Prims.field i a) p) l)
  | Tpat_record (l, _) -> List.concat_map (fun (_, l, p) -> cond st env (label_field l a) p) l
  | Tpat_constant c -> [ const_test (typed a p) c ]
  | Tpat_construct (_, { cstr_tag = Cstr_extension (path, const); _ }, l, _) ->
      let e = resolve_ext st p.pat_env path in
      let head = if const then a else Prims.field 0 a in
      Prims.app Prims.same [ head; e ] :: List.concat (List.mapi (fun i p -> cond st env (Prims.field (i + 1) a) p) l)
  | Tpat_construct (_, c, l, _) ->
      (if single c then [] else [ test (typed a p) [ con_label c ] ]) @ List.concat_map (fun (a, p) -> cond st env a p) (con_args c a l)
  | Tpat_variant (n, arg, _) -> test a [ variant_label n ] :: (match arg with Some p -> cond st env (Prims.field 1 a) p | None -> [])
  | Tpat_or (x, y, _) when irrefutable x -> Check.see_all x; Check.leave_pat y; []
  | Tpat_or (_, y, _) when irrefutable y -> Check.see_all p; []
  | Tpat_or (x, y, _) -> (
      match labels p with
      | Some ls -> Check.see_all p; [ test (typed a p) ls ]
      | None ->
          let c x = match cond st env a x with [] -> mk B (Bool true) | c :: l -> List.fold_left (fun a b -> mk B (And (a, b))) c l in
          [ mk B (Or (c x, c y)) ])
  | Tpat_array (_, l) ->
      Prims.app (Prims.op ~prec:1 ~eff:Prims.looks "size" (Printf.sprintf "vm.size(%%0) == %d" (List.length l)) [ V ] B) [ a ]
      :: List.concat (List.mapi (fun i q -> cond st env (array_part p.pat_env p.pat_type i a) q) l)
  | Tpat_lazy _ -> bug p.pat_loc "lazy pattern inside of an or-pattern"

let conj = function
  | [] -> mk B (Bool true)
  | c :: l -> List.fold_left (fun a b -> mk B (And (a, b))) c l

(** Where the variable of an or-pattern comes from. *)
let rec find_var st env id a p =
  let first l = List.find_map (fun x -> x) l in
  match p.pat_desc with
  | Tpat_var (x, _, _) -> if Ident.same x id then Some (typed a p) else None
  | Tpat_alias (q, x, _, _, _) -> if Ident.same x id then Some (typed a p) else find_var st env id a q
  | Tpat_tuple l -> first (List.mapi (fun i (_, p) -> find_var st env id (Prims.field i a) p) l)
  | Tpat_record (l, _) -> first (List.map (fun (_, l, p) -> find_var st env id (label_field l a) p) l)
  | Tpat_construct (_, c, l, _) -> first (List.map (fun (a, p) -> find_var st env id a p) (con_args c a l))
  | Tpat_variant (_, Some q, _) -> find_var st env id (Prims.field 1 a) q
  | Tpat_array (_, l) -> first (List.mapi (fun i q -> find_var st env id (array_part p.pat_env p.pat_type i a) q) l)
  | Tpat_or (x, y, _) -> (
      match find_var st env id a x, find_var st env id a y with
      | Some u, Some v -> if same_access u v then Some u else Some (mk u.r (If (conj (cond st env a x), u, coerce u.r v)))
      | u, None -> u
      | None, v -> v)
  | _ -> None

let short_label e =
  (* A name for a part of a value: the name of its label. *)
  let rec go e =
    match e.d with
    | Op ({ name = "field"; text; _ }, _) -> (
        let i = String.index text ',' in
        let s = String.sub text (i + 2) (String.length text - i - 3) in
        match String.rindex_opt s '.' with Some i -> Names.ident (String.sub s (i + 1) (String.length s - i - 1)) | None -> "x")
    | Conv x -> go x
    | _ -> "x"
  in
  go e

(** The steps that find the first row that matches. [known] are the parts of the value that have a variable already. *)
let rec steps_of st known rows : step list =
  match rows with
  | [] -> []
  | r :: rest -> (
      let todo, binds = open_row r.todo r.binds in
      let r = { r with todo; binds } in
      match todo with
      | [] -> r.rhs (known_binds known r.binds) @ if r.guarded then steps_of st known rest else []
      | (a, p) :: more -> (
          let with_var ?(a = a) k =
            let a = typed a p in
            match a.d with
            | Var _ -> k known a
            | _ -> (
                match List.find_opt (fun (b, _) -> same_access a b) known with
                | Some (_, v) -> Check.excuse_node "are matched in more than one place" a; k known (mk ~loc:a.loc v.vrepr (Var v))
                | None ->
                    let name =
                      match List.find_map (fun r -> List.find_map (fun b -> if same_access a (typed_as b.from b.benv b.bty) then Some (Ident.name b.id) else None) (snd (open_row r.todo r.binds))) (r :: rest) with
                      | Some n -> n
                      | None -> short_label a
                    in
                    let v = var name a.r in
                    Bind (v, a) :: k ((a, v) :: known) (mk ~loc:a.loc a.r (Var v)))
          in
          let simple = match p.pat_desc with Tpat_construct (_, { cstr_tag = Cstr_extension _; _ }, _, _) -> false | Tpat_construct _ | Tpat_variant _ -> true | _ -> labels p <> None in
          if simple then
            with_var (fun known x ->
                (* Rows that look at the same part come together. *)
                let same_part b = same_access a b in
                let sub q =
                  match labels q, q.pat_desc with
                  | Some ls, (Tpat_or _ | Tpat_constant _) -> Check.see_all q; Some (ls, [])
                  | _, Tpat_construct (_, { cstr_tag = Cstr_extension _; _ }, _, _) -> None
                  | _, Tpat_construct (_, c, l, _) -> Check.see_pat q; Some ([ con_label c ], con_args c x l)
                  | _, Tpat_variant (n, arg, _) -> Check.see_pat q; Some ([ variant_label n ], match arg with Some p -> [ Prims.field 1 x, p ] | None -> [])
                  | _ -> None
                in
                let rec take arms rows =
                  match rows with
                  | [] -> arms, []
                  | r :: rest -> (
                      let todo, binds = open_row r.todo r.binds in
                      match todo with
                      | (b, q) :: more when same_part b -> (
                          match sub q with
                          | None -> arms, rows
                          | Some (ls, parts) -> (
                              let r' = { r with todo = parts @ more; binds } in
                              match arms with
                              | (ls', l) :: old when ls' = ls -> take ((ls, r' :: l) :: old) rest
                              | _ -> if List.exists (fun (ls', _) -> List.exists (fun k -> List.mem k ls') ls) arms then arms, rows else take ((ls, [ r' ]) :: arms) rest))
                      | _ -> arms, rows)
                in
                let arms, left = take [] (r :: rest) in
                let arms = List.rev_map (fun (ls, l) -> ls, List.rev l) arms in
                let count = List.fold_left (fun n (ls, _) -> n + List.length ls) 0 arms in
                let complete = count >= constructors p in
                let arms = List.map (fun (ls, l) -> ls, steps_of st known l) arms in
                Switch (x, arms, complete) :: steps_of st known left)
          else
            match p.pat_desc with
            | Tpat_constant c -> Check.see_pat p; with_var (fun known x -> When (const_test x c, steps_of st known [ { r with todo = more } ]) :: steps_of st known rest)
            | Tpat_construct (_, { cstr_tag = Cstr_extension (path, const); _ }, l, _) ->
                Check.see_pat p;
                with_var (fun known x ->
                    let e = resolve_ext st p.pat_env path in
                    let head = if const then x else Prims.field 0 x in
                    let inl = match p.pat_desc with Tpat_construct (_, c, _, _) -> c.cstr_inlined <> None | _ -> false in
                    let parts = if inl then List.map (fun p -> x, p) l else List.mapi (fun i p -> Prims.field (i + 1) x, p) l in
                    When (Prims.app Prims.same [ head; e ], steps_of st known [ { r with todo = parts @ more } ]) :: steps_of st known rest)
            | Tpat_array (_, l) ->
                Check.see_pat p;
                with_var (fun known x ->
                    let parts = List.mapi (fun i q -> array_part p.pat_env p.pat_type i x, q) l in
                    When (Prims.app (Prims.op ~prec:1 ~eff:Prims.looks "size" (Printf.sprintf "vm.size(%%0) == %d" (List.length l)) [ V ] B) [ x ], steps_of st known [ { r with todo = parts @ more } ])
                    :: steps_of st known rest)
            | Tpat_lazy q ->
                Check.see_pat p;
                let v = var "forced" V in
                Bind (v, !force_ st a) :: steps_of st known ({ r with todo = (mk V (Var v), q) :: more } :: rest)
            | Tpat_or _ ->
                with_var (fun known x ->
                    let c = conj (cond st p.pat_env x p) in
                    let more_binds = List.map (fun (id, _, ty, _) -> { id; from = Option.get (find_var st p.pat_env id x p); benv = p.pat_env; bty = ty }) (pat_bound_idents_full p) in
                    When (c, steps_of st known [ { r with todo = more; binds = List.rev_append more_binds r.binds } ]) :: steps_of st known rest)
            | _ -> bug p.pat_loc "pattern"))

(** Uses the variables that hold parts of the value already. *)
and known_binds known l =
  List.map (fun b -> match List.find_opt (fun (a, _) -> same_access b.from a || same_access (typed_as b.from b.benv b.bty) a) known with Some (_, v) -> { b with from = mk v.vrepr (Var v) } | None -> b) l

(** Makes sure that the steps end. If the match is known to be complete, the last test is not needed. *)
let rec close total last steps =
  match List.rev steps with
  | Done _ :: _ -> steps
  | When (c, l) :: before when total ->
      (* A condition that does something is a guard. The compiler does not count cases with one when it finds that a match is
         complete, so this one is never reached. *)
      Check.excuse "are guards of cases that are never reached" c;
      List.rev_append before (close total last l)
  | [ Switch (e, arms, _) ] when total -> [ Switch (e, List.map (fun (ls, l) -> ls, close total last l) arms, true) ]
  | Switch (e, arms, _) :: before when total -> List.rev_append before [ Switch (e, List.map (fun (ls, l) -> ls, close total last l) arms, true) ]
  | _ -> steps @ [ Done (if total then mk V (Trap "match") else last ()) ]

(* ---------------------------------------------------------------- trying out a match *)

(** A case while it is tried out: its pattern, whether it has a guard, and what comes after it, to know the case again. *)
type tried = { whole : pattern; guard : bool; ask : Typedtree.expression option; after : Typedtree.expression option }

let tried : tried list ref = ref []
let of_cases l = List.filter_map (fun c -> if c.c_rhs.exp_desc = Texp_unreachable then None else Some { whole = c.c_lhs; guard = c.c_guard <> None; ask = c.c_guard; after = Some c.c_rhs }) l
let of_pattern p = [ { whole = p; guard = false; ask = None; after = None } ]

(** The end of a case. While it is tried out, it says which case this is, and what the variables are. *)
let arrive st ?after real =
  if not !Probe.on then real ()
  else
    let rec find i = function
      | c :: l -> if (match c.after, after with Some a, Some b -> a == b | None, None -> true | _ -> false) then i, c else find (i + 1) l
      | [] -> assert false
    in
    let i, c = find 0 !tried in
    let last = [ Done (Probe.arrived i (List.map (fun id -> match Hashtbl.find_opt st.ivals (key id) with Some (Val e) when e.d <> Unit -> e | _ -> Probe.unit_) (pat_bound_idents c.whole))) ] in
    if c.guard then [ When (Probe.guard i, last) ] else last

(** Two kinds of matches do not do the same as with OCaml's native compiler, so the translator stops at them, unless the
    instructions say [any_cases], which only programs for tests do:
    - With several cases, OCaml can force a lazy value for a case that no value comes to, or for one that has the same result as
      the case before it.
    - A guard can change a mutable field or an array that a later case looks at. OCaml often looks before the guard runs, and only
      once. Whether a guard can change something is known only later, see [guards_that_change]. *)
let any_cases = ref false

(** The guards after which a later case looks at something that can change; and what they became. *)
let risky : (int, unit) Hashtbl.t = Hashtbl.create 10
let asked_guards : (Location.t * exp) list ref = ref []

let check_cases cases =
  if not !any_cases then begin
    let changing (p : pattern) =
      let found = ref false in
      let looks (type k) (p : k general_pattern) = match p.pat_desc with Tpat_any -> false | _ -> true in
      let pat (type k) it (p : k general_pattern) =
        (match p.pat_desc with
        | Tpat_lazy _ when List.length cases > 1 -> refuse p.pat_loc "a lazy pattern in one of several cases"
        | Tpat_record (l, _) when List.exists (fun (_, (d : Data_types.label_description), q) -> d.lbl_mut = Mutable && looks q) l -> found := true
        | Tpat_array (_, l) when List.exists looks l -> found := true
        | _ -> ());
        Tast_iterator.default_iterator.pat it p
      in
      let it = { Tast_iterator.default_iterator with pat } in
      it.pat it p;
      !found
    in
    let rec go = function
      | (c, _) :: l ->
          Option.iter (fun g -> if List.exists snd l then Hashtbl.replace risky (Check.number_of g) ()) c.ask;
          go l
      | [] -> ()
    in
    go (List.map (fun c -> c, changing c.whole) cases)
  end

(** The steps that [build] makes for these cases. They are tried out first, see [Probe]. The value is in one expression, or each
    part of a tuple in its own, if it is anywhere. *)
let compiled st loc ~total value cases build =
  check_cases cases;
  let roots v =
    (* What is matched can be a constant. *)
    let known x v = Option.value ~default:v (Probe.fixed same_access x) in
    match value, v with
    | `Whole x, _ -> let v = known x v in v, [ x, v ]
    | `Parts l, Probe.Blk (_, a) when Array.length a = List.length l ->
        let parts = Array.of_list l in
        Array.iteri (fun i x -> Option.iter (fun x -> a.(i) <- known x a.(i)) x) parts;
        (* The same variable may be there twice. *)
        for j = 1 to Array.length a - 1 do
          for i = 0 to j - 1 do
            match parts.(i), parts.(j) with Some x, Some y when same_access x y -> a.(j) <- a.(i) | _ -> ()
          done
        done;
        v, List.concat (List.mapi (fun i x -> match x with Some x -> [ x, a.(i) ] | None -> []) l)
    | `Parts _, _ -> v, []
  in
  tried := cases;
  Probe.check
    ~complain:(fun s -> Check.complain "%s: %s" (Check.place loc) s)
    ~ext:(resolve_ext st) ~same:same_access ~positions:Prims.positions ~total ~roots
    (List.map (fun c -> { Probe.pattern = c.whole; guarded = c.guard }) cases)
    build;
  build ()

(* ---------------------------------------------------------------- expressions *)

let deref_only id body =
  (* Whether a reference is only read and written, and by no function that could outlive it. *)
  let ok = ref true and depth = ref 0 in
  let is_id e = match e.exp_desc with Texp_ident (Path.Pident i, _, _) -> Ident.same i id | _ -> false in
  let open Tast_iterator in
  let inside it f = incr depth; f it; decr depth in
  let expr it e =
    match e.exp_desc with
    | Texp_apply ({ exp_desc = Texp_ident (_, _, { val_kind = Val_prim { prim_name = "%field0" | "%incr" | "%decr"; _ }; _ }); _ }, [ (_, Arg x) ]) when is_id x -> if !depth > 0 then ok := false
    | Texp_apply ({ exp_desc = Texp_ident (_, _, { val_kind = Val_prim { prim_name = "%setfield0"; _ }; _ }); _ }, [ (_, Arg x); (_, Arg y) ]) when is_id x ->
        if !depth > 0 then ok := false;
        it.expr it y
    | Texp_ident (Path.Pident i, _, _) when Ident.same i id -> ok := false
    | Texp_function _ | Texp_lazy _ | Texp_object _ | Texp_letop _ | Texp_pack _ -> inside it (fun it -> default_iterator.expr it e)
    | Texp_struct_item _ -> inside it (fun it -> default_iterator.expr it e)
    | _ -> default_iterator.expr it e
  in
  let it = { default_iterator with expr } in
  it.expr it body;
  !ok

let as_ref e =
  match e.exp_desc with
  | Texp_apply ({ exp_desc = Texp_ident (_, _, { val_kind = Val_prim { prim_name = "%makemutable"; _ }; _ }); _ }, [ (_, Arg x) ]) -> Some x
  | _ -> None

let is_unit_pat p = match p.pat_desc with Tpat_construct (_, c, [], _) -> is_type c Predef.path_unit | _ -> false

let is_function e = match e.exp_desc with Texp_function _ -> true | _ -> false

let seq a b = match a.d with Unit -> b | _ -> mk ~loc:b.loc b.r (Seq (coerce U a, b))

(** Binds a value that is used more than once. *)
let bind ?(name = "t") e k =
  if simple e then k e
  else
      let v = var name e.r in
      let b = k (mk ~loc:e.loc e.r (Var v)) in
      mk ~loc:b.loc b.r (Let (v, e, b))

let owner_name cx name = if cx.owner = "" then Names.ident name else cx.owner ^ "_" ^ name

(* Statement about a [Cases] with only one way through. *)
let rec tidy r steps =
  match steps with
  | [ Done e ] -> coerce r e
  | Bind (v, a) :: l -> mk r (Let (v, a, tidy r l))
  | _ -> mk r (Cases (coerce_steps r steps))

(* Why an expression has no node of its own. *)
let dissolved = "are tuples whose parts are used on their own"
let with_name = "are functions that have a name"
let rest_of_list = "are rests of lists"
let called = "are names of what is called"
let became_variable = "are references that became variables"
(* Places of shifts by 63 for which somebody looked at what the native compiler makes of them. *)
let known_shifts : (string, unit) Hashtbl.t = Hashtbl.create 3

(* The number that OCaml's compiler knows an expression to be. *)
let rec fixed_int e =
  let two f a b = match fixed_int a, fixed_int b with Some a, Some b -> Some (f a b) | _ -> None in
  match e.d with
  | Int n -> Some n
  | Named (_, x) | Conv x -> fixed_int x
  | Op ({ name = "addint"; _ }, [ a; b ]) -> two ( + ) a b
  | Op ({ name = "subint"; _ }, [ a; b ]) -> two ( - ) a b
  | Op ({ name = "mulint"; _ }, [ a; b ]) -> two ( * ) a b
  | Op ({ name = "andint"; _ }, [ a; b ]) -> two ( land ) a b
  | Op ({ name = "orint"; _ }, [ a; b ]) -> two ( lor ) a b
  | Op ({ name = "xorint"; _ }, [ a; b ]) -> two ( lxor ) a b
  | Op ({ name = "lslint"; _ }, [ a; b ]) -> two ( lsl ) a b
  | Op ({ name = "lsrint"; _ }, [ a; b ]) -> two ( lsr ) a b
  | Op ({ name = "asrint"; _ }, [ a; b ]) -> two ( asr ) a b
  | Op ({ name = "negint"; _ }, [ a ]) -> Option.map ( ~- ) (fixed_int a)
  | Op ({ name = "succint"; _ }, [ a ]) -> Option.map succ (fixed_int a)
  | Op ({ name = "predint"; _ }, [ a ]) -> Option.map pred (fixed_int a)
  | _ -> None

let is_opaque e = match e.exp_desc with Texp_apply ({ exp_desc = Texp_ident (_, _, { val_kind = Val_prim { prim_name = "%opaque"; _ }; _ }); _ }, _) -> true | _ -> false

let unneeded = "are names that are matched, but no case looks at the value"

(** Whether a pattern does more than give a name to a value. *)
let rec looks p =
  let rec empty p = match p.pat_desc with Tpat_any -> true | Tpat_construct (_, c, l, _) -> single c && List.for_all empty l | Tpat_tuple l -> List.for_all (fun (_, p) -> empty p) l | _ -> false in
  match p.pat_desc with Tpat_var _ -> false | Tpat_alias (p, _, _, _, _) -> looks p | Tpat_or (a, b, _) -> (not (always_fits p)) && (looks a || looks b) | _ -> not (empty p)

let rec looks_at_part i p =
  match p.pat_desc with Tpat_tuple l -> looks (snd (List.nth l i)) | Tpat_or (a, b, _) -> (not (always_fits p)) && (looks_at_part i a || looks_at_part i b) | _ -> false

let rec exp st cx e : exp =
  let x = exp0 st cx e in
  let x = if x.loc == Location.none then { x with loc = e.exp_loc } else x in
  Check.becomes e x;
  x

and exp0 st cx e : exp =
  let loc = e.exp_loc in
  let env = e.exp_env in
  let ty = repr_of env e.exp_type in
  match e.exp_desc with
  | Texp_ident (path, _, { val_kind = Val_prim p; _ }) -> prim_value st cx loc env path p e.exp_type
  | Texp_ident (path, _, _) -> (
      match resolve_value st env path with
      | Val x -> { x with loc; n = fresh () }
      | Fun f -> f.valued <- true; mk ~loc V (FnVal f)
      | Ext p -> prim_value st cx loc env path p e.exp_type)
  | Texp_constant c -> (
      match c with
      | Const_int n -> mk ~loc I (Int n)
      | Const_char c -> mk ~loc I (Char c)
      | Const_string (s, _, _) -> mk ~loc V (Const (Cstr s))
      | Const_float s -> mk ~loc F (Float s)
      | Const_int32 n -> mk ~loc V (Const (Cint32 n))
      | Const_int64 n -> mk ~loc V (Const (Cint64 n))
      | Const_nativeint n -> mk ~loc V (Const (Cnative n)))
  | Texp_let (Nonrecursive, l, body) -> lets ~scope:body st cx l (fun () -> exp st cx body)
  | Texp_let (Recursive, l, body) -> letrec st cx l (fun () -> exp st cx body)
  | Texp_function (ps, body) ->
      let f = func st cx "fun" loc env e.exp_type ps body in
      f.valued <- true;
      mk ~loc V (FnVal f)
  | Texp_apply (f, args) -> apply st cx loc e f args
  | Texp_match (arg, cases, effs, partial) ->
      if effs <> [] then bug loc "effect handler";
      match_ st cx loc ty arg cases partial
  | Texp_try (body, cases, effs) ->
      if effs <> [] then bug loc "effect handler";
      let x = var "exn" V in
      let b = coerce ty (exp st cx body) in
      let steps = handler st cx loc ty x cases in
      mk ~loc ty (Try (b, x, tidy ty steps))
  | Texp_tuple l -> mk_block st cx loc 0 "" (List.map snd l)
  | Texp_construct (_, c, args) -> construct st cx loc env c args
  | Texp_variant (n, None) -> mk ~loc V (Named ("V.int(Q." ^ Names.ident n ^ ")", mk V (Const (Cint (variant_number n)))))
  | Texp_variant (n, Some a) ->
      let tag = mk V (Named ("V.int(Q." ^ Names.ident n ^ ")", mk V (Const (Cint (variant_number n))))) in
      let a = exp st cx a in
      { (block 0 [ tag; a ]) with loc }
  | Texp_record { fields; representation; extended_expression } -> record st cx loc env fields representation extended_expression
  | Texp_field (a, _, l) -> { (label_field l (coerce V (exp st cx a))) with loc }
  | Texp_atomic_loc (a, _, l) -> block 0 [ exp st cx a; int l.lbl_pos ]
  | Texp_setfield (a, _, l, v) -> (
      let a = coerce V (exp st cx a) in
      let v' = exp st cx v in
      let v' = if is_immediate v.exp_env v.exp_type && v'.r = V then mk V (Conv (mk I (Conv v'))) else v' in
      match l.lbl_repres with
      | Record_float -> Prims.app ~loc (Prims.op ~eff:Prims.writes "setffield" (Printf.sprintf "vm.fset(%%0, %d, %%1)" l.lbl_pos) [ V; F ] U) [ a; v' ]
      | Record_extension _ -> Prims.set_field ~loc (l.lbl_pos + 1) a v'
      | _ -> Prims.set_field ~loc ~name:(label_name l) l.lbl_pos a v')
  | Texp_array (_, l) -> (
      let xs = List.map (exp st cx) l in
      let kind = array_kind env e.exp_type in
      match kind with
      | _ when l = [] -> mk ~loc V (Named ("V.ATOM", mk V Unit))
      | Lambda.Pfloatarray -> mk ~loc V (Op (Prims.op ~eff:Prims.allocs "floats" ("vm.floats([" ^ String.concat ", " (List.mapi (fun i _ -> "%" ^ string_of_int i) xs) ^ "], sp)") (List.map (fun _ -> F) xs) V, List.map (coerce F) xs))
      | Lambda.Pgenarray -> mk ~loc V (Op (Prims.op ~eff:Prims.allocs "array" ("vm.array([" ^ String.concat ", " (List.mapi (fun i _ -> "%" ^ string_of_int i) xs) ^ "], sp)") (List.map (fun _ -> V) xs) V, List.map (coerce V) xs))
      | _ -> mk ~loc V (Block (0, "", List.map (coerce V) xs)))
  | Texp_ifthenelse (c, a, b) ->
      let c = coerce B (exp st cx c) in
      let a = coerce ty (exp st cx a) in
      let b = match b with Some b -> coerce ty (exp st cx b) | None -> { unit_ with r = ty } in
      mk ~loc ty (If (c, a, b))
  | Texp_sequence (a, b) ->
      let a = coerce U (exp st cx a) in
      let b = exp st cx b in
      mk ~loc:b.loc b.r (Seq (a, b))
  | Texp_while (c, b) ->
      let c = coerce B (exp st cx c) in
      mk ~loc U (While (c, coerce U (exp st cx b)))
  | Texp_for (id, _, lo, hi, dir, b) ->
      let lo = coerce I (exp st cx lo) and hi = coerce I (exp st cx hi) in
      let v = var (Ident.name id) I in
      Hashtbl.replace st.ivals (key id) (Val (v_of v));
      mk ~loc U (For (v, lo, hi, dir = Upto, coerce U (exp st cx b)))
  | Texp_assert (({ exp_desc = Texp_construct (_, { cstr_name = "false"; _ }, _); _ } as a), l) -> Check.explain "are the false of assert false" a; { (raise_assert_failure l) with r = ty; loc }
  | Texp_assert (c, l) ->
      let c = coerce B (exp st cx c) in
      mk ~loc U (If (c, unit_, coerce U (raise_assert_failure l)))
  | Texp_lazy a -> lazy_ st cx loc a
  | Texp_pack m -> module_exp st (nowhere cx) m None
  | Texp_struct_item (i, body) -> items st { cx with static = false; path = None } [ i ] None (fun _ -> exp st cx body)
  | Texp_letop { let_; ands; param; body; partial } ->
      let use op = match op.bop_op_val.val_kind with Val_prim p -> prim_value st cx loc env op.bop_op_path p op.bop_op_type | _ -> ( match resolve_value st env op.bop_op_path with Val x -> x | Fun f -> f.valued <- true; mk V (FnVal f) | Ext p -> prim_value st cx loc env op.bop_op_path p op.bop_op_type) in
      let call f args = match f.d with FnVal g when List.length g.params = List.length args && g.tupled = 0 -> direct loc g args | _ -> mk ~loc V (Apply (f, List.map (coerce V) args)) in
      let rec loop left = function
        | [] -> left
        | a :: rest -> bind ~name:"left" left (fun left -> bind ~name:"right" (exp st cx a.bop_exp) (fun right -> loop (call (use a) [ left; right ]) rest))
      in
      let x = loop (exp st cx let_.bop_exp) ands in
      (* A match that fails is reported where the body stands, see [transl_letop] in translcore.ml. *)
      let at = body.c_rhs.exp_loc in
      let f = func ~whole:at st cx "fun" loc env e.exp_type [] (Tfunction_cases { cases = [ body ]; partial; param; loc = at; exp_extra = None; attributes = [] }) in
      f.valued <- true;
      call (use let_) [ x; mk V (FnVal f) ]
  | Texp_extension_constructor (_, p) -> resolve_ext st env p
  | Texp_unreachable -> mk ty (Trap "unreachable")
  | Texp_send (o, m) -> send st cx loc env o m []
  | Texp_new (p, _, _) -> (
      let c = resolve_class st env p in
      match c.make with
      | None -> bug loc "new object of a virtual class"
      | Some f when c.plain -> direct loc f []
      | Some f -> f.valued <- true; mk ~loc V (FnVal f))
  | Texp_instvar (self, p, _) -> mk ~loc V (Ivar (self_of st env self, ivar st p))
  | Texp_setinstvar (self, p, _, x) ->
      let x = coerce V (exp st cx x) in
      mk ~loc U (SetIvar (self_of st env self, ivar st p, x))
  | Texp_object (s, _) -> object_ st cx loc None s
  | Texp_override _ -> bug loc "copy of an object"

and mk_block st cx loc tag name l =
  let xs = List.map (exp st cx) l in
  { (block ~name tag xs) with loc }

and construct st cx loc env c args =
  if c.cstr_name = "::" && is_list c then list st cx loc args
  else
    match c.cstr_tag, args with
    | Cstr_constant n, _ -> constant_con ~loc c n
    | Cstr_unboxed, [ a ] -> exp st cx a
    | _, [ a ] when c.cstr_inlined <> None -> exp st cx a
    | Cstr_block n, _ -> mk_block st cx loc n (con_name c) args
    | Cstr_extension (p, true), _ -> resolve_ext st env p
    | Cstr_extension (p, false), _ ->
        let xs = List.map (exp st cx) args in
        { (block 0 (resolve_ext st env p :: xs)) with loc }
    | _ -> bug loc "constructor"

and list st cx loc args =
  match args with
  | [ a; b ] -> (
      let x = coerce V (exp st cx a) in
      let rest = match b.exp_desc with Texp_construct (_, _, (_ :: _ as l)) -> Check.explain rest_of_list b; list st cx b.exp_loc l | Texp_construct (_, _, []) -> Check.explain rest_of_list b; mk V (Const (Cint 0)) | _ -> coerce V (exp st cx b) in
      match consts [ x; rest ] with
      | Some l -> mk ~loc V (Const (Cblock (0, l)))
      | None -> (
          match rest.d with
          | List (l, t) -> Check.excuse_node "are lists that go on the one before them" rest; mk ~loc V (List (x :: l, t))
          | _ -> mk ~loc V (List ([ x ], rest))))
  | _ -> bug loc "list"

and record st cx loc env fields rep init =
  let n = Array.length fields in
  let build old =
    let xs =
      Array.to_list
        (Array.mapi
           (fun i (l, d) ->
             match d with
             | Overridden (_, x) -> exp st cx x
             | Kept _ ->
                 ignore i;
                 label_field l (Option.get old))
           fields)
    in
    let mut = Array.exists (fun (l, _) -> l.lbl_mut = Mutable) fields in
    match rep with
    | Record_regular -> block ~loc ~mut 0 xs
    | Record_inlined t -> block ~loc ~mut t xs
    | Record_unboxed _ -> List.hd xs
    | Record_float -> mk ~loc V (Op (Prims.op ~eff:Prims.allocs "floats" ("vm.floats([" ^ String.concat ", " (List.init n (fun i -> "%" ^ string_of_int i)) ^ "], sp)") (List.map (fun _ -> F) xs) V, List.map (coerce F) xs))
    | Record_extension p -> block ~loc ~mut 0 (resolve_ext st env p :: xs)
  in
  match init with
  | None -> build None
  | Some i -> bind ~name:"init" (coerce V (exp st cx i)) (fun x -> build (Some x))

and lazy_ st cx loc a =
  let forward x = mk ~loc V (Op (Prims.op ~eff:Prims.allocs "forward" "vm.forward(%0, sp)" [ V ] V, [ coerce V x ])) in
  match Typeopt.classify_lazy_argument { a with exp_env = Load.env a.exp_env } with
  | `Constant_or_function | `Identifier `Other -> coerce V (exp st cx a)
  | `Float_that_cannot_be_shortcut | `Identifier `Forward_value -> forward (exp st cx a)
  | `Other ->
      let f = new_fn st cx (fresh_name st cx.prefix (owner_name cx "lazy")) a.exp_loc in
      f.params <- [ var "u" U ];
      f.ret <- V;
      f.body <- coerce V (exp st { cx with owner = owner_name cx "lazy" } a);
      f.valued <- true;
      finish st f;
      mk ~loc V (Op (Prims.op ~eff:Prims.allocs "lazy" "vm.lazy_(%0, sp)" [ V ] V, [ mk V (FnVal f) ]))

(* ---------------------------------------------------------------- let *)

and lets ?scope st cx l (body : unit -> exp) : exp =
  match l with
  | [] -> body ()
  | b :: rest -> (
      let p = b.vb_pat in
      let next () = lets ?scope st cx rest body in
      let var_of p = match p.pat_desc with Tpat_var (id, _, _) -> Some id | _ -> None in
      match var_of p with
      | Some id when is_function b.vb_expr ->
          let f = named_function st cx id b in
          Hashtbl.replace st.ivals (key id) (Fun f);
          let k = next () in
          mk ~loc:k.loc k.r (LetFun ([ f ], k))
      | Some id -> (
          Check.see_pat p;
          match as_ref b.vb_expr with
          | Some x when (match scope with Some e -> deref_only id e | None -> false) ->
              (* A reference that never leaves the function is a variable. *)
              Check.explain became_variable b.vb_expr;
              (match b.vb_expr.exp_desc with Texp_apply (f, _) -> Check.explain became_variable f | _ -> ());
              let e = exp st cx x in
              let r = match repr_of x.exp_env x.exp_type with U -> V | r -> r in
              let v = var ~mut:true (Ident.name id) r in
              Hashtbl.replace st.ivals (key id) (Val (v_of v));
              let k = next () in
              mk ~loc:k.loc k.r (Let (v, coerce r e, k))
          | _ ->
              let x = match b.vb_expr.exp_desc with Texp_object (s, _) -> let x = object_ st cx b.vb_expr.exp_loc (Some (Ident.name id)) s in Check.becomes b.vb_expr x; x | _ -> exp st cx b.vb_expr in
              let r = repr_of p.pat_env p.pat_type in
              bind_var st id r x next)
      | None when p.pat_desc = Tpat_any || is_unit_pat p ->
          Check.see_pat p;
          let x = exp st cx b.vb_expr in
          let k = next () in
          mk ~loc:k.loc k.r (Seq (coerce U x, k))
      | None -> let_pattern st cx b next)

(** [let x = e in ...] *)
and bind_var st id r e next =
  match e.d with
  | FnVal f when not f.stub ->
      Check.excuse_node with_name e;
      Hashtbl.replace st.ivals (key id) (Fun f);
      next ()
  | _ ->
      if r = U then begin
        Hashtbl.replace st.ivals (key id) (Val unit_);
        let k = next () in
        seq e k
      end
      else begin
        let v = var (Ident.name id) r in
        Hashtbl.replace st.ivals (key id) (Val (v_of v));
        let k = next () in
        mk ~loc:k.loc k.r (Let (v, coerce r e, k))
      end

and let_pattern st cx b next =
  let p = b.vb_pat in
  match p.pat_desc with
  | Tpat_tuple _ when not (quiet p) -> let_parts st cx p b.vb_expr next
  | _ -> let_whole st p.pat_loc cx b next

(** A tuple in a [let] whose parts can fail or do something when they are looked at. The compiler matches each part as soon as
    it is computed, from right to left, and does so inside of the branches of the expression, see [for_let] in matching.ml. *)
and let_parts st cx p e next =
  let loc = p.pat_loc in
  let rec both p e k =
    match p.pat_desc, e.exp_desc with
    | Tpat_tuple ps, Texp_tuple es -> Check.see_pat p; Check.explain dissolved e; List.fold_left2 (fun k (_, p) (_, e) () -> both p e k) k ps es ()
    | _ -> bind_pattern st loc p (exp st cx e) k
  in
  match e.exp_desc with
  | Texp_tuple _ -> both p e next
  | _ ->
      let x = coerce V (exp st cx e) in
      (* The parts of a value that was built already. *)
      let rec leaf p x k =
        match p.pat_desc, x.d with
        | Tpat_tuple ps, Block (0, "", l) when List.length l = List.length ps -> Check.see_pat p; Check.excuse_node dissolved x; List.fold_left2 (fun k (_, p) x () -> leaf p x k) k ps l ()
        | Tpat_tuple ps, Const (Cblock (0, l)) when List.length l = List.length ps -> Check.see_pat p; Check.excuse_node dissolved x; List.fold_left2 (fun k (_, p) c () -> leaf p (mk V (Const c)) k) k ps l ()
        | _ -> bind_pattern st loc p x k
      in
      let ids = pat_bound_idents_full p in
      let rec has_tuple (x : exp) =
        match x.d with
        | Let (_, _, b) | Seq (_, b) | LetFun (_, b) -> has_tuple b
        | If (_, a, b) | Try (a, _, b) -> has_tuple a || has_tuple b
        | Cases l -> List.exists tuple_step l
        | Block (0, "", _) | Const (Cblock (0, _)) -> true
        | _ -> false
      and tuple_step = function
        | When (_, l) | Attempt (_, _, _, l) -> List.exists tuple_step l
        | Switch (_, arms, _) -> List.exists (fun (_, l) -> List.exists tuple_step l) arms
        | Bind _ -> false
        | Done e -> has_tuple e
      in
      let rec leaves (x : exp) =
        match x.d with
        | Let (v, a, b) -> { x with d = Let (v, a, leaves b); ef = None }
        | Seq (a, b) -> { x with d = Seq (a, leaves b); ef = None }
        | LetFun (l, b) -> { x with d = LetFun (l, leaves b); ef = None }
        | If (c, a, b) -> { x with d = If (c, leaves a, leaves b); ef = None }
        | Try (a, v, b) -> { x with d = Try (leaves a, v, leaves b); ef = None }
        | Cases l -> { x with d = Cases (List.map step l); ef = None }
        | Raise _ | Trap _ -> x
        | _ ->
            (* What the variables get comes out as a tuple. *)
            leaf p x (fun () -> mk V (Block (0, "", List.map (fun (id, _, _, _) -> match Hashtbl.find st.ivals (key id) with Val a -> coerce V a | _ -> assert false) ids)))
      and step = function
        | When (c, l) -> When (c, List.map step l)
        | Switch (e, arms, k) -> Switch (e, List.map (fun (ls, l) -> ls, List.map step l) arms, k)
        | Attempt (v, e, x, l) -> Attempt (v, e, x, List.map step l)
        | Bind _ as b -> b
        | Done e -> Done (coerce V (leaves e))
      in
      if not (has_tuple x) then bind_pattern st loc p x next
      else
        let y = leaves x in
        let v = var "t" V in
        let binds = List.mapi (fun i (id, _, ty, _) -> { id; from = Prims.field i (v_of v); benv = p.pat_env; bty = ty }) ids in
        let steps = bind_all st binds (fun () -> [ Done (next ()) ]) in
        let k = tidy (result_repr steps) steps in
        mk ~loc:k.loc k.r (Let (v, y, k))

(** Matches a value that was not looked at yet. *)
and bind_pattern st loc p x next =
  match p.pat_desc with
  | Tpat_any -> Check.see_pat p; let k = next () in seq (coerce U x) k
  | _ ->
      let name = match p.pat_desc with Tpat_var (id, _, _) | Tpat_alias (_, id, _, _, _) -> Ident.name id | _ -> "t" in
      let r = match repr_of p.pat_env p.pat_type with U -> V | r -> r in
      let v = var name r in
      let row = { todo = [ mk r (Var v), p ]; binds = []; guarded = false; rhs = (fun binds -> bind_all st binds (fun () -> arrive st (fun () -> [ Done (next ()) ]))) } in
      let total = irrefutable p in
      let steps = compiled st loc ~total (`Whole (v_of v)) (of_pattern p) (fun () -> negate (close total (fun () -> raise_match_failure loc) (steps_of st [] [ row ]))) in
      let k = tidy (result_repr steps) steps in
      mk ~loc:k.loc k.r (Let (v, coerce r x, k))

and let_whole st loc cx b next =
  let p = b.vb_pat in
  let row a = { todo = a; binds = []; guarded = false; rhs = (fun binds -> bind_all st binds (fun () -> arrive st (fun () -> [ Done (next ()) ]))) } in
  let finish wrap value todo =
    let total = irrefutable p in
    wrap (compiled st loc ~total value (of_pattern p) (fun () -> negate (close total (fun () -> raise_match_failure loc) (steps_of st [] [ row todo ]))))
  in
  match p.pat_desc, b.vb_expr.exp_desc with
  | Tpat_tuple ps, Texp_tuple es ->
      (* No tuple is made. The parts are evaluated from right to left. *)
      Check.see_pat p;
      Check.explain dissolved b.vb_expr;
      let vs =
        List.map2
          (fun (_, p) (_, e) ->
            let x = exp st cx e in
            let name = match p.pat_desc with Tpat_var (id, _, _) | Tpat_alias (_, id, _, _, _) -> Ident.name id | _ -> "t" in
            match p.pat_desc with
            | Tpat_any -> Check.see_pat p; None, x, p
            | _ -> Some (var name (match repr_of p.pat_env p.pat_type with U -> V | r -> r)), x, p)
          ps es
      in
      let todo = List.filter_map (fun (v, _, p) -> match v with Some v -> Some (mk v.vrepr (Var v), p) | None -> None) vs in
      finish
        (fun steps ->
          let r = result_repr steps in
          List.fold_left (fun k (v, x, _) -> match v with Some v -> mk ~loc:k.loc k.r (Let (v, coerce v.vrepr x, k)) | None -> seq (coerce U x) k) (tidy r steps) vs)
        (`Parts (List.map (fun (v, _, _) -> Option.map (fun v -> mk v.vrepr (Var v)) v) vs))
        todo
  | _ ->
      let x = exp st cx b.vb_expr in
      let name = match p.pat_desc with Tpat_alias (_, id, _, _, _) -> Ident.name id | _ -> "t" in
      let r = match repr_of p.pat_env p.pat_type with U -> V | r -> r in
      let v = var name r in
      finish
        (fun steps ->
          let k = tidy (result_repr steps) steps in
          mk ~loc:k.loc k.r (Let (v, coerce r x, k)))
        (`Whole (mk r (Var v)))
        [ mk r (Var v), p ]

and result_repr steps =
  (* The representation of what comes out of the last step. *)
  let rec go = function
    | [] -> None
    | Done e :: _ -> if diverges e then None else Some e.r
    | When (_, l) :: r | Attempt (_, _, _, l) :: r -> ( match go l with Some x -> Some x | None -> go r)
    | Switch (_, arms, _) :: r -> ( match List.find_map (fun (_, l) -> go l) arms with Some x -> Some x | None -> go r)
    | Bind _ :: r -> go r
  in
  Option.value ~default:V (go steps)

(** For a single row: fails first, so that what follows is not nested. *)
and negate steps =
  match steps with
  | [ When (c, l); Done ({ d = Raise _; _ } as f) ] -> When (Prims.app Prims.not_ [ c ], [ Done f ]) :: negate (l @ [ Done f ])
  | [ Switch (a, [ (ls, l) ], false); Done ({ d = Raise _; _ } as f) ] -> When (Prims.app Prims.not_ [ test a ls ], [ Done f ]) :: negate (l @ [ Done f ])
  | Bind (v, a) :: l -> Bind (v, a) :: negate l
  | Done e :: _ -> [ Done e ]
  | l -> l

(** Gives the variables of a pattern their values. *)
and bind_all st (binds : bound list) (k : unit -> step list) : step list =
  let seen = Hashtbl.create 5 in
  let l =
    List.filter_map
      (fun b ->
        if Hashtbl.mem seen (key b.id) then None
        else begin
          Hashtbl.replace seen (key b.id) ();
          let r = repr_of b.benv b.bty in
          let name = Ident.name b.id in
          if r = U then (Hashtbl.replace st.ivals (key b.id) (Val unit_); None)
          else
            let a = coerce r b.from in
            match a.d with
            | Var v when v.vname = name && not v.vmut -> Hashtbl.replace st.ivals (key b.id) (Val a); None
            | _ ->
                let v = var name r in
                Hashtbl.replace st.ivals (key b.id) (Val (v_of v));
                Some (Bind (v, a))
        end)
      (List.rev binds)
  in
  l @ k ()

and letrec st cx l (body : unit -> exp) : exp =
  let ids = List.map (fun b -> match b.vb_pat.pat_desc with Tpat_var (id, _, _) -> id | _ -> bug b.vb_loc "pattern in let rec") l in
  let bs = List.combine ids l in
  let funs, others = List.partition (fun (_, b) -> is_function b.vb_expr) bs in
  let fs = List.map (fun (id, b) -> let f = declare_function st cx id b in Hashtbl.replace st.ivals (key id) (Fun f); f, b) funs in
  let vs = List.map (fun (id, b) -> let v = var (Ident.name id) V in Hashtbl.replace st.ivals (key id) (Val (v_of v)); v, b) others in
  List.iter (fun (f, b) -> define_function st cx f b) fs;
  let defs = List.map (fun (v, b) -> Check.see_pat b.vb_pat; let x = coerce V (exp st cx b.vb_expr) in v, rec_shape l b x, x) vs in
  let now, later = first_computed defs in
  let k = body () in
  let k = List.fold_right (fun (v, _, x) k -> seq (complete (v_of v) x) k) later k in
  let k = if fs = [] then k else mk ~loc:k.loc k.r (LetFun (List.map fst fs, k)) in
  let k = List.fold_right (fun (v, _, x) (k : exp) -> mk ~loc:k.loc k.r (Let (v, x, k))) now k in
  List.fold_right (fun (v, s, _) (k : exp) -> mk ~loc:k.loc k.r (Let (v, mk V (StandIn s), k))) later k

(** The order of recursive values is that of `compile_letrec` in value_rec_compiler.ml: blocks that stand for those that refer to
    others, then the values that do not, the functions, and at last what the blocks stand for. *)
and first_computed : 'a. ('a * shape * exp) list -> ('a * shape * exp) list * ('a * shape * exp) list =
 fun l -> List.partition (fun (_, s, _) -> match s with Computed -> true | _ -> false) l

(** Puts a recursive value into the block that stands for it. *)
and complete at x = Prims.app (Prims.op ~eff:Prims.writes "update" "vm.update(%0, %1)" [ V; V ] U) [ at; x ]

(** What stands for a recursive value until it is complete. OCaml's compiler says whether there is something. *)
and rec_shape l (b : Typedtree.value_binding) x =
  let known = Hashtbl.create 5 in
  let rec go ~made x =
    match x.d with
    | Block (t, _, l) -> Fields (t, List.length l)
    | Const (Cblock (t, l)) | Named (_, { d = Const (Cblock (t, l)); _ }) -> Fields (t, List.length l)
    | Named ("V.ATOM", _) -> Fields (0, 0)
    | List _ -> Fields (0, 2)
    (* OCaml puts another lazy value around one that somebody can have seen already. *)
    | (Op ({ name = "lazy" | "forward"; _ }, _) | StandIn (Fields ((246 | 250), _))) when not made -> bug b.vb_loc "a recursive lazy value that has another name before"
    | Op ({ name = "lazy"; _ }, _) -> Fields (246, 1)
    | Op ({ name = "forward"; _ }, _) -> Fields (250, 1)
    | Op ({ name = "floats"; _ }, l) -> Numbers (List.length l)
    | Op ({ name = "array"; _ }, l) -> Either (List.length l)
    | FnVal f -> Closure (f, true)
    | Conv a -> go ~made a
    | Var v -> ( match Hashtbl.find_opt known v.vid with Some a -> go ~made:false a | None -> bug b.vb_loc "a recursive value that is another one")
    | Let (v, a, k) -> Hashtbl.replace known v.vid a; go ~made k
    | Seq (_, k) | LetFun (_, k) -> go ~made k
    (* A recursive value of another group. *)
    | StandIn s -> s
    (* Only one way leads to a value: a pattern that does not always fit, or a case that always raises. *)
    | Cases l -> only ~made (results l)
    | If (_, a, k) | Try (a, _, k) -> only ~made [ a; k ]
    | _ -> bug b.vb_loc "a recursive value of an unknown kind"
  and only ~made l = match List.filter (fun e -> not (diverges e)) l with [ x ] -> go ~made x | _ -> bug b.vb_loc "a recursive value that is made in several places"
  and results l =
    List.concat_map
      (function
        | Done e -> [ e ]
        | When (_, l) | Attempt (_, _, _, l) -> results l
        | Switch (_, arms, _) -> List.concat_map (fun (_, l) -> results l) arms
        | Bind (v, a) -> Hashtbl.replace known v.vid a; [])
      l
  in
  let id = Compiler.id_of b in
  match List.assoc id (List.map2 (fun b a -> Compiler.id_of b, a) l (Compiler.ask l)) with
  | Now -> Computed
  (* `lazy (fun ...)` is the function itself. *)
  | Plain -> ( match go ~made:true x with Closure (f, _) -> Closure (f, false) | _ -> bug b.vb_loc "a recursive function that is something else")
  | Later_function -> ( match go ~made:true x with Closure _ as s -> s | _ -> bug b.vb_loc "a recursive function that is something else")
  | Later n -> ( match go ~made:true x with Closure _ -> bug b.vb_loc "a recursive value that is a function" | s -> if words s = n then s else bug b.vb_loc "a recursive value of another size")

(* ---------------------------------------------------------------- functions *)

and declare_function st cx id b =
  let name = Ident.name id in
  let n = if cx.static && cx.owner = "" then toplevel_name st cx.prefix name else fresh_name st cx.prefix (owner_name cx (Names.ident name)) in
  let f = new_fn st cx n b.vb_loc in
  let f = { f with cvar = var name V } in
  (match b.vb_expr.exp_desc with
  | Texp_function (ps, body) -> prepare st f b.vb_expr.exp_env b.vb_expr.exp_type ps body
  | _ -> assert false);
  f.ftype <- (if cx.static && cx.owner = "" then type_text b.vb_expr.exp_env b.vb_pat.pat_type else "");
  f

and define_function st cx f b =
  Check.see_pat b.vb_pat;
  Check.explain with_name b.vb_expr;
  match b.vb_expr.exp_desc with
  | Texp_function (ps, body) ->
      let short = String.sub f.fname (String.length cx.prefix + 1) (String.length f.fname - String.length cx.prefix - 1) in
      fill ~whole:b.vb_expr.exp_loc st { cx with owner = short } f ps body;
      finish st f
  | _ -> assert false

and named_function st cx id b =
  let f = declare_function st cx id b in
  define_function st cx f b;
  f

and func ?whole st cx name loc env ty ps body =
  let f = new_fn st cx (fresh_name st cx.prefix (owner_name cx name)) loc in
  prepare st f env ty ps body;
  let short = String.sub f.fname (String.length cx.prefix + 1) (String.length f.fname - String.length cx.prefix - 1) in
  fill ~whole:(Option.value ~default:loc whole) st { cx with owner = short } f ps body;
  finish st f;
  f

(** Its only argument is a tuple that no caller has to make. *)
and tuple_params ps body =
  let arity p = match p.pat_desc with Tpat_tuple l -> Some (List.length l) | _ -> None in
  let rec flat p = match p.pat_desc with Tpat_tuple _ | Tpat_any -> true | Tpat_or (a, b, _) -> flat a && flat b && pat_bound_idents p = [] | _ -> false in
  match ps, body with
  | [], Tfunction_cases { cases = { c_lhs; _ } :: _ as cases; _ } when arity c_lhs <> None && List.for_all (fun c -> flat c.c_lhs && (c.c_guard = None || match c.c_lhs.pat_desc with Tpat_or _ -> false | _ -> true)) cases -> arity c_lhs
  | [ { fp_kind = Tparam_pat p; _ } ], Tfunction_body _ -> arity p
  | _ -> None

(** Fixes how a function is called, before anything that calls it is translated. A method takes its object first. *)
and prepare ?self st f _env _ty ps body =
  ignore st;
  let result = match body with Tfunction_body e -> repr_of e.exp_env e.exp_type | Tfunction_cases { cases = { c_rhs; _ } :: _; _ } -> repr_of c_rhs.exp_env c_rhs.exp_type | _ -> V in
  f.ret <- result;
  match tuple_params ps body with
  | Some n when self = None ->
      f.tupled <- n;
      let pats = match ps, body with
        | [ { fp_kind = Tparam_pat p; _ } ], _ -> [ p ]
        | _, Tfunction_cases { cases; _ } -> List.map (fun c -> c.c_lhs) cases
        | _ -> [] in
      let part i =
        let l = List.filter_map (fun p -> match p.pat_desc with Tpat_tuple l -> Some (snd (List.nth l i)) | _ -> None) pats in
        let name = List.find_map (fun p -> match p.pat_desc with Tpat_var (id, _, _) | Tpat_alias (_, id, _, _, _) -> Some (Ident.name id) | _ -> None) l in
        let p = List.hd l in
        let r = repr_of p.pat_env p.pat_type in
        let r = if List.for_all (fun q -> repr_of q.pat_env q.pat_type = r) l then r else V in
        var (match name with Some n -> n | None -> "p") r
      in
      f.params <- List.init n part
  | _ ->
      let of_pat name p = var name (repr_of p.pat_env p.pat_type) in
      let named id = let n = Ident.name id in if n = "*opt*" then "opt" else if n = "param" then "p" else n in
      let ps' =
        List.map
          (fun p ->
            match p.fp_kind with
            | Tparam_pat q -> of_pat (named p.fp_param) q
            | Tparam_optional_default (q, _) ->
                let n = match q.pat_desc with Tpat_var (id, _, _) -> Ident.name id ^ "_opt" | _ -> "opt" in
                var n V)
          ps
      in
      let last =
        match body with
        | Tfunction_cases { cases; param; _ } -> (
            match cases with
            | [] -> [ var "p" V ]
            | c :: _ ->
                let r = repr_of c.c_lhs.pat_env c.c_lhs.pat_type in
                let r = if List.for_all (fun c -> repr_of c.c_lhs.pat_env c.c_lhs.pat_type = r) cases then r else V in
                [ var (named param) r ])
        | _ -> []
      in
      f.params <- Option.to_list self @ ps' @ last

(** [whole] is the place of the whole function. When its only argument is a tuple, a match that fails is reported there. *)
and fill ?(self = false) ~whole st cx f ps body =
  let result e = coerce f.ret e in
  let cases_steps ?original value todo cases partial loc =
    let rows () = List.filter_map (fun c -> case_row st cx f.ret c todo) cases in
    let total = partial = Total in
    compiled st loc ~total value (of_cases (Option.value ~default:cases original)) (fun () -> close total (fun () -> raise_match_failure loc) (steps_of st [] (rows ())))
  in
  if f.tupled > 0 then begin
    let value = `Parts (List.map (fun v -> Some (mk v.vrepr (Var v))) f.params) in
    let parts p = Check.see_pat p; match p.pat_desc with Tpat_tuple l -> List.map2 (fun v (_, p) -> mk v.vrepr (Var v), p) f.params l | _ -> [] in
    match ps, body with
    | [ { fp_kind = Tparam_pat p; fp_partial; _ } ], Tfunction_body e ->
        let row () = { todo = parts p; binds = []; guarded = false; rhs = (fun b -> bind_all st b (fun () -> arrive st (fun () -> [ Done (result (exp st cx e)) ]))) } in
        let total = fp_partial = Total in
        f.body <- tidy f.ret (compiled st whole ~total value (of_pattern p) (fun () -> negate (close total (fun () -> raise_match_failure whole) (steps_of st [] [ row () ]))))
    | _, Tfunction_cases { cases = original; partial; loc; _ } ->
        let whole = if Check.takes_tuple ps body then whole else loc in
        let cases = List.concat_map (fun c -> match alternatives c.c_lhs with [ p ] -> [ { c with c_lhs = p } ] | l -> List.map (fun p -> { c with c_lhs = p }) l) original in
        f.body <- tidy f.ret (cases_steps ~original value parts cases partial whole)
    | _ -> assert false
  end
  else begin
    let rec go ps vs =
      match ps, vs with
      | [], _ -> (
          match body, vs with
          | Tfunction_body e, _ -> [ Done (result (exp st cx e)) ]
          | Tfunction_cases { cases; partial; loc; param; _ }, [ v ] ->
              if v.vrepr = U then Hashtbl.replace st.ivals (key param) (Val unit_) else Hashtbl.replace st.ivals (key param) (Val (v_of v));
              cases_steps (`Whole (v_of v)) (fun p -> [ v_of v, p ]) cases partial loc
          | _ -> assert false)
      | p :: ps, v :: vs -> (
          match p.fp_kind with
          | Tparam_pat q -> (
              let simple q = match q.pat_desc with Tpat_var (id, _, _) -> Some id | _ -> None in
              match simple q with
              | Some id ->
                  Check.see_pat q;
                  Hashtbl.replace st.ivals (key id) (Val (if v.vrepr = U then unit_ else v_of v));
                  go ps vs
              | None when q.pat_desc = Tpat_any || is_unit_pat q -> Check.see_pat q; go ps vs
              | None ->
                  let row = { todo = [ v_of v, q ]; binds = []; guarded = false; rhs = (fun b -> bind_all st b (fun () -> arrive st (fun () -> go ps vs))) } in
                  let total = p.fp_partial = Total in
                  compiled st p.fp_loc ~total (`Whole (v_of v)) (of_pattern q) (fun () -> negate (close total (fun () -> raise_match_failure p.fp_loc) (steps_of st [] [ row ]))))
          | Tparam_optional_default (q, d) ->
              let dflt = exp st cx d in
              let r = match repr_of q.pat_env q.pat_type with U -> V | r -> r in
              let some = coerce r (Prims.field 0 (v_of v)) in
              let value = mk ~loc:d.exp_loc r (If (test (v_of v) [ Lcon ("None", 1) ], coerce r dflt, some)) in
              let name = match q.pat_desc with Tpat_var (id, _, _) -> Ident.name id | _ -> "t" in
              let w = var name r in
              let row = { todo = [ mk r (Var w), q ]; binds = []; guarded = false; rhs = (fun b -> bind_all st b (fun () -> arrive st (fun () -> go ps vs))) } in
              let total = p.fp_partial = Total in
              Bind (w, value) :: compiled st p.fp_loc ~total (`Whole (v_of w)) (of_pattern q) (fun () -> negate (close total (fun () -> raise_match_failure p.fp_loc) (steps_of st [] [ row ]))))
      | _ -> assert false
    in
    f.body <- tidy f.ret (go ps (if self then List.tl f.params else f.params))
  end

(** A case of a match as a row, or nothing if it cannot be reached. *)
and case_row st cx r (c : Typedtree.value Typedtree.case) (todo : pattern -> (exp * pattern) list) : row option =
  if c.c_rhs.exp_desc = Texp_unreachable then None
  else
    let rhs binds =
      bind_all st binds (fun () ->
          arrive st ~after:c.c_rhs @@ fun () ->
          match c.c_guard with
          | None -> [ Done (coerce r (exp st cx c.c_rhs)) ]
          | Some g ->
              let ask = coerce B (exp st cx g) in
              if (not !Probe.on) && Hashtbl.mem risky (Check.number_of g) then asked_guards := (g.exp_loc, ask) :: !asked_guards;
              [ When (ask, [ Done (coerce r (exp st cx c.c_rhs)) ]) ])
    in
    Some { todo = todo c.c_lhs; binds = []; guarded = c.c_guard <> None; rhs }

and handler st cx loc r x cases =
  let rows () = List.filter_map (fun c -> case_row st cx r c (fun p -> [ v_of x, p ])) cases in
  compiled st loc ~total:false (`Whole (v_of x)) (of_cases cases) (fun () -> close false (fun () -> mk V (Raise (v_of x))) (steps_of st [] (rows ())))

and match_ st cx loc r arg cases partial =
  let split c = split_pattern c.c_lhs in
  let vals = List.filter (fun c -> fst (split c) <> None) cases and exns = List.filter (fun c -> snd (split c) <> None) cases in
  let value_case c = match fst (split c) with Some p -> { c with c_lhs = p } | None -> assert false in
  let exn_case c = match snd (split c) with Some p -> { c with c_lhs = p } | None -> assert false in
  let total = partial = Total in
  (* The cases up to the first one that always fits. *)
  let rec reached = function c :: l -> if c.c_guard = None && always_fits (value_case c).c_lhs then [ c ] else c :: reached l | [] -> [] in
  let rows todo = List.filter_map (fun c -> case_row st cx r (value_case c) todo) vals in
  let fail () = raise_match_failure loc in
  match arg.exp_desc with
  | Texp_tuple es when exns = [] && List.for_all (fun c -> tuple_like (value_case c).c_lhs) vals ->
      Check.explain dissolved arg;
      let xs = List.map (fun (_, e) -> exp st cx e, e) es in
      let vs =
        List.mapi
          (fun i (x, e) ->
            if simple x then None, x
            else
                let name = List.find_map (fun c -> match (value_case c).c_lhs.pat_desc with Tpat_tuple l -> ( match (snd (List.nth l i)).pat_desc with Tpat_var (id, _, _) | Tpat_alias (_, id, _, _, _) -> Some (Ident.name id) | _ -> None) | _ -> None) vals in
                let v = var (match name with Some n -> n | None -> "t") x.r in
                Some v, x)
          xs
      in
      let parts = List.map (fun (v, x) -> match v with Some v -> v_of v | None -> x) vs in
      let todo p = Check.see_pat p; match p.pat_desc with Tpat_tuple l -> List.map2 (fun a (_, p) -> a, p) parts l | _ -> [] in
      let rows () =
        List.concat_map
          (fun c ->
            let c = value_case c in
            match alternatives c.c_lhs with
            | [ p ] -> Option.to_list (case_row st cx r { c with c_lhs = p } todo)
            (* Not with a guard: if it says no, the other alternatives do not count any more, and it must not run again. *)
            | l when pat_bound_idents c.c_lhs = [] && small c.c_rhs && c.c_guard = None -> List.filter_map (fun p -> case_row st cx r { c with c_lhs = p } todo) l
            | l ->
                (* One condition for all alternatives. *)
                let conds = List.map (fun p -> conj (List.concat_map (fun (a, p) -> cond st p.pat_env a p) (todo p))) l in
                let c1 = match conds with c :: l -> List.fold_left (fun a b -> mk B (Or (a, b))) c l | [] -> assert false in
                let binds =
                  List.map
                    (fun (id, _, ty, _) ->
                      let from =
                        List.fold_right2
                          (fun p cnd acc ->
                            let here = List.find_map (fun (a, q) -> find_var st q.pat_env id a q) (todo p) in
                            match here, acc with
                            | Some u, Some v -> if same_access u v then Some u else Some (mk u.r (If (cnd, u, coerce u.r v)))
                            | u, None -> u
                            | None, v -> v)
                          l conds None
                      in
                      { id; from = Option.get from; benv = c.c_lhs.pat_env; bty = ty })
                    (pat_bound_idents_full c.c_lhs)
                in
                let row = case_row st cx r c (fun _ -> []) in
                (match row with
                | None -> []
                | Some row -> [ { row with todo = []; guarded = true; rhs = (fun _ -> [ When (c1, row.rhs binds) ]) } ]))
          (reached vals)
      in
      List.iteri (fun i (x, _) -> if simple x && not (List.exists (fun c -> looks_at_part i (value_case c).c_lhs) (reached vals)) then Check.excuse_node unneeded x) xs;
      let steps = compiled st loc ~total (`Parts (List.map Option.some parts)) (of_cases (List.map value_case vals)) (fun () -> close total fail (steps_of st [] (rows ()))) in
      (* The parts of a tuple that is matched are computed from left to right, unlike everything else. *)
      List.fold_right (fun (v, x) k -> match v with Some v -> mk ~loc:k.loc k.r (Let (v, x, k)) | None -> k) vs (tidy r steps)
  | _ ->
      let x = match arg.exp_desc with Texp_tuple es when exns = [] -> let x = in_order st cx arg.exp_loc es in Check.becomes arg x; x | _ -> exp st cx arg in
      let name =
        match List.find_map (fun c -> match (value_case c).c_lhs.pat_desc with Tpat_var (id, _, _) | Tpat_alias (_, id, _, _, _) -> Some (Ident.name id) | _ -> None) vals with
        | Some n -> n
        | None -> short_label x
      in
      if simple x && not (List.exists (fun c -> looks (value_case c).c_lhs) (reached vals)) then Check.excuse_node unneeded x;
      let steps ?(total = total) x = compiled st loc ~total (`Whole x) (of_cases (List.map value_case vals)) (fun () -> close total fail (steps_of st [] (rows (fun p -> [ x, p ])))) in
      if exns = [] then
        match x.d with
        | Var { vmut = false; _ } when x.r <> U -> tidy r (steps x)
        | Unit -> tidy r (steps x)
        | _ when x.r = U -> seq x (tidy r (steps unit_))
        | _ ->
            let v = var name x.r in
            let k = tidy r (steps (v_of v)) in
            mk ~loc:k.loc k.r (Let (v, x, k))
      else begin
        (* The cases for values run outside of the handler. *)
        let v = var name x.r in
        let ex = var "exn" V in
        let hs = handler st cx loc r ex (List.map exn_case exns) in
        mk ~loc r (Cases (coerce_steps r (Attempt (v, mk ~loc:arg.exp_loc x.r (Seq (unit_, x)), ex, hs) :: steps ~total:(total || vals = []) (v_of v))))
      end

(** A tuple whose parts are computed from left to right. *)
and in_order st cx loc es =
  let xs = List.map (fun (_, e) -> exp st cx e) es in
  let vs = List.map (fun x -> if simple x then None, x else let v = var "t" (if x.r = U then V else x.r) in Some v, coerce v.vrepr x) xs in
  let tuple = mk ~loc V (Block (0, "", List.map (fun (v, x) -> coerce V (match v with Some v -> v_of v | None -> x)) vs)) in
  List.fold_right (fun (v, x) k -> match v with Some v -> mk ~loc k.r (Let (v, x, k)) | None -> k) vs tuple

and tuple_like p =
  match p.pat_desc with Tpat_tuple _ | Tpat_any -> true | Tpat_or (a, b, _) -> tuple_like a && tuple_like b | _ -> false

(** Whether an expression is short enough to be written twice. *)
and small e = match e.exp_desc with Texp_constant _ | Texp_ident _ -> true | Texp_construct (_, _, []) -> true | _ -> false

(* ---------------------------------------------------------------- applications *)

(** Calls a function that is known, with all its arguments. *)
and direct loc f args =
  let args =
    if f.tupled > 0 then
      match args with
      | [ ({ d = Block (0, "", l); _ } as a) ] when List.length l = f.tupled -> Check.excuse_node dissolved a; `Args (List.map2 (fun v a -> coerce v.vrepr a) f.params l)
      | [ ({ d = Const (Cblock (0, l)); _ } as a) ] when List.length l = f.tupled -> Check.excuse_node dissolved a; `Args (List.map2 (fun v c -> coerce v.vrepr (mk V (Const c))) f.params l)
      | [ a ] -> `Tuple a
      | _ -> assert false
    else `Args (List.map2 (fun v a -> coerce v.vrepr a) f.params args)
  in
  match args with
  | `Args l -> mk ~loc f.ret (Call (f, l))
  | `Tuple a -> bind ~name:"t" (coerce V a) (fun a -> mk ~loc f.ret (Call (f, List.mapi (fun i v -> coerce v.vrepr (Prims.field i a)) f.params)))

and generic loc f args = if args = [] then f else mk ~loc V (Apply (coerce V f, List.map (coerce V) args))

(** Applies a function to all the arguments given, however many it takes. *)
and call loc f args =
  match f.d with
  | FnVal g ->
      let n = if g.tupled > 0 then 1 else List.length g.params in
      let k = List.length args in
      if k >= n then Check.excuse_node called f;
      if k = n then direct loc g args
      else if k > n then begin
        (* All arguments come first, from right to left. *)
        let vs = List.map (fun a -> if simple a then None, a else let v = var "t" (if a.r = U then V else a.r) in Some v, coerce v.vrepr a) args in
        let xs = List.map (fun (v, a) -> match v with Some v -> v_of v | None -> a) vs in
        let first = List.filteri (fun i _ -> i < n) xs and rest = List.filteri (fun i _ -> i >= n) xs in
        let k = generic loc (direct loc g first) rest in
        List.fold_left (fun k (v, a) -> match v with Some v -> mk ~loc k.r (Let (v, a, k)) | None -> k) k vs
      end
      else begin
        let l = List.init (k + 1) (fun i -> "%" ^ string_of_int i) in
        mk ~loc V (Op (Prims.op ~eff:Prims.allocs "partial" (Printf.sprintf "vm.partial(%s, [%s], sp)" (List.hd l) (String.concat ", " (List.tl l))) (List.map (fun _ -> V) l) V, f :: List.map (coerce V) args))
      end
  | Seq _ | Let _ | LetFun _ when List.exists (fun a -> not (simple a)) args && known f <> None ->
      (* What is done to find a known function is done after the arguments. *)
      let vs = List.map (fun a -> if simple a then None, a else let v = var "t" (if a.r = U then V else a.r) in Some v, coerce v.vrepr a) args in
      let xs = List.map (fun (v, a) -> match v with Some v -> v_of v | None -> a) vs in
      let rec go f =
        match f.d with
        | Seq (a, b) -> let k = go b in { f with r = k.r; d = Seq (a, k) }
        | Let (v, a, b) -> let k = go b in { f with r = k.r; d = Let (v, a, k) }
        | LetFun (l, b) -> let k = go b in { f with r = k.r; d = LetFun (l, k) }
        | _ -> call loc f xs
      in
      List.fold_left (fun k (v, a) -> match v with Some v -> mk ~loc k.r (Let (v, a, k)) | None -> k) (go f) vs
  | _ -> generic loc f args

(** The function that an expression ends with, if it is a known one. *)
and known f = match f.d with FnVal g -> Some g | Seq (_, f) | Let (_, _, f) | LetFun (_, f) -> known f | _ -> None

and apply st cx loc e f args =
  match f.exp_desc with
  | Texp_ident (path, _, { val_kind = Val_prim p; _ }) when List.length args >= p.prim_arity && List.for_all (function _, Arg _ -> true | _ -> false) args ->
      Check.explain called f;
      let args = List.map (function _, Arg a -> a | _ -> assert false) args in
      let first = List.filteri (fun i _ -> i < p.prim_arity) args and rest = List.filteri (fun i _ -> i >= p.prim_arity) args in
      if rest = [] then prim_app st cx loc e.exp_env path p f.exp_type first (Some e)
      else begin
        let rest = List.map (exp st cx) rest in
        let vs = List.map (fun a -> if simple a then None, a else let v = var "t" (if a.r = U then V else a.r) in Some v, coerce v.vrepr a) rest in
        let xs = List.map (fun (v, a) -> match v with Some v -> v_of v | None -> a) vs in
        let k = generic loc (prim_app st cx loc e.exp_env path p f.exp_type first None) xs in
        List.fold_left (fun k (v, a) -> match v with Some v -> mk ~loc k.r (Let (v, a, k)) | None -> k) k vs
      end
  | Texp_send (o, m) when List.for_all (function _, Arg _ -> true | _ -> false) args -> Check.explain called f; send st cx loc e.exp_env o m (List.map (function _, Arg a -> exp st cx a | _ -> assert false) args)
  | _ ->
      let g = exp st cx f in
      match g.d, args with
      | FnVal { fname = "Stdlib.op_caret"; _ }, [ (_, Arg a); (_, Arg b) ] ->
          let b = exp st cx b in
          Check.excuse_node called g;
          Prims.app ~loc (Prims.op ~eff:Prims.allocs "concat" "vm.concat(%0, %1, sp)" [ V; V ] V) [ exp st cx a; b ]
      | _ ->
      let args = List.map (fun (l, a) -> (match a with Arg a -> Some (exp st cx a) | Omitted () -> None), Btype.is_optional l) args in
      if List.for_all (fun (a, _) -> a <> None) args then call loc g (List.map (fun (a, _) -> Option.get a) args) else omitted st cx loc g args

(** Some arguments are missing in the middle: makes a function that waits for them. As in [Translcore.transl_apply]. *)
and omitted st cx loc g args =
  let defs = ref [] in
  let protect name (e : exp) =
    if simple e then e
    else
        let v = var name (if e.r = U then V else e.r) in
        defs := (v, coerce v.vrepr e) :: !defs;
        v_of v
  in
  let rec build (g : exp) (acc : (exp * bool) list) = function
    | (None, optional) :: l ->
        let now, later = if List.for_all snd acc then [], acc else acc, [] in
        let saved = !defs in
        defs := [];
        let g = if now = [] then g else call loc g (List.rev_map fst now) in
        let h = protect "func" g in
        let later = List.map (fun (a, o) -> protect "arg" a, o) later in
        let l = List.map (fun (a, o) -> Option.map (protect "arg") a, o) l in
        let mine = !defs in
        defs := saved;
        let f = new_fn st cx (fresh_name st cx.prefix (owner_name cx "fun")) loc in
        let p = var "p" V in
        let body = build h ((v_of p, optional) :: later) l in
        (match body.d with
        | FnVal inner when List.memq inner st.pending && inner.stub ->
            (* One function for all the arguments that are missing. *)
            st.pending <- List.filter (fun x -> x != inner) st.pending;
            f.params <- p :: inner.params;
            f.body <- inner.body;
            f.ret <- inner.ret
        | _ ->
            f.params <- [ p ];
            f.body <- body;
            f.ret <- body.r);
        f.stub <- true;
        f.valued <- true;
        finish st f;
        List.fold_right (fun (v, e) k -> mk ~loc k.r (Let (v, e, k))) mine (mk ~loc V (FnVal f))
    | (Some a, optional) :: l -> build g ((a, optional) :: acc) l
    | [] -> call loc g (List.rev_map fst acc)
  in
  build g [] args

(* ---------------------------------------------------------------- primitives *)

and prim_app st cx loc env path (p : Primitive.description) fty args whole : exp =
  let xs () = List.map (exp st cx) args in
  let param_types =
    let rec go ty n =
      if n = 0 then []
      else match (let env = Load.env env in try Typeopt.is_function_type env ty with Not_found | Ctype.Cannot_expand -> None) with Some (a, r) -> a :: go r (n - 1) | None -> []
    in
    go fty (List.length args)
  in
  let result_type = match whole with Some e -> Some e.exp_type | None -> None in
  prim_exp st cx loc env path p param_types result_type (xs ()) (List.map (fun e -> Some e) args)

and prim_exp st cx loc env _path (p : Primitive.description) types result xs orig : exp =
  (* With more than five arguments there are two functions, one for bytecode. *)
  let name = if p.prim_arity > 5 && p.prim_native_name <> "" then p.prim_native_name else p.prim_name in
  let typ i = List.nth_opt types i in
  let result_repr = match result with Some t -> repr_of env t | None -> V in
  let compare_kind () =
    let constant = List.exists (function Some { exp_desc = Texp_construct (_, { cstr_tag = Cstr_constant _; _ }, _); _ } | Some { exp_desc = Texp_variant (_, None); _ } -> true | _ -> false) orig in
    match typ 0 with
    | Some t ->
        let is q = base_type env t q in
        if constant && (name = "%equal" || name = "%notequal") then `Ints
        else if is Predef.path_int || is Predef.path_char || is_immediate env t then `Ints
        else if is Predef.path_float then `Floats
        else if is Predef.path_string || is Predef.path_bytes then `Strings
        else if is Predef.path_nativeint || is Predef.path_int32 || is Predef.path_int64 then `Boxed
        else `Any
    | None -> `Any
  in
  let app = Prims.app ~loc in
  let two f = match xs with [ a; b ] -> f a b | _ -> bug loc name in
  (* For what needs no argument, except that it is evaluated. *)
  let after e = List.fold_right (fun x k -> seq (coerce U x) k) xs e in
  let cmp_text = function "%equal" -> "==", 1 | "%notequal" -> "!=", 1 | "%lessthan" -> "<", 2 | "%lessequal" -> "<=", 2 | "%greaterthan" -> ">", 2 | _ -> ">=", 2 in
  match name with
  | "%identity" | "%bytes_to_string" | "%bytes_of_string" | "%opaque" -> List.hd xs
  | "%ignore" -> ignore_value (List.hd xs); coerce U (List.hd xs)
  | "%field0" | "%field1" -> (
      let i = if name = "%field0" then 0 else 1 in
      match xs with
      | [ ({ d = Var { vmut = true; _ }; _ } as x) ] when i = 0 -> { x with loc }
      | [ x ] ->
          (* Pairs do not change, references do. *)
          let mut = match typ 0 with Some t -> ( match get_desc (let env = Load.env env in try Ctype.expand_head_opt env t with Not_found | Ctype.Cannot_expand -> t) with Ttuple _ -> false | _ -> true) | None -> true in
          { (Prims.field ~mut i (coerce V x)) with loc }
      | _ -> bug loc name)
  | "%setfield0" -> (
      match xs with
      | [ ({ d = Var ({ vmut = true; _ } as v); _ } as x); b ] -> Check.excuse_node became_variable x; mk ~loc U (Assign (v, coerce v.vrepr b))
      | [ a; b ] ->
          let b = match typ 1 with Some t when b.r = V && is_immediate env t -> mk V (Conv (mk I (Conv b))) | _ -> b in
          Prims.set_field ~loc 0 (coerce V a) b
      | _ -> bug loc name)
  | "%setfield1" -> two (fun a b -> Prims.set_field ~loc 1 (coerce V a) b)
  | "%incr" | "%decr" -> (
      let d = if name = "%incr" then 1 else -1 in
      match xs with
      | [ ({ d = Var ({ vmut = true; _ } as v); _ } as x) ] ->
          Check.excuse_node became_variable x;
          mk ~loc U (Assign (v, Prims.app (Hashtbl.find Prims.table (if d = 1 then "%succint" else "%predint")) [ mk I (Var v) ]))
      | _ -> app (Hashtbl.find Prims.table name) xs)
  | "%makemutable" -> { (block ~mut:true ~name:"ref" 0 xs) with loc }
  | "%makeblock" -> { (block 0 xs) with loc }
  | "%raise" | "%reraise" | "%raise_notrace" -> { (mk ~loc V (Raise (coerce V (List.hd xs)))) with r = result_repr }
  | "%raise_with_backtrace" -> two (fun a b -> bind ~name:"exn" (coerce V a) (fun a -> { (seq b (mk ~loc V (Raise a))) with r = V }))
  | "%sequand" -> two (fun a b -> mk ~loc B (And (coerce B a, coerce B b)))
  | "%sequor" -> two (fun a b -> mk ~loc B (Or (coerce B a, coerce B b)))
  | "%apply" -> two (fun f x -> call loc f [ x ])
  | "%revapply" -> two (fun x f -> call loc f [ x ])
  | "%eq" | "%noteq" ->
      two (fun a b ->
          let t = if name = "%eq" then "==" else "!=" in
          let r = match typ 0 with Some t -> if base_type env t Predef.path_int || base_type env t Predef.path_char then I else if base_type env t Predef.path_bool then B else V | None -> V in
          app (Prims.op ~prec:1 (if name = "%eq" then "same" else "differ") ("%0 " ^ t ^ " %1") [ r; r ] B) [ a; b ])
  | "%equal" | "%notequal" | "%lessthan" | "%lessequal" | "%greaterthan" | "%greaterequal" -> (
      let t, prec = cmp_text name in
      match compare_kind () with
      | `Ints ->
          two (fun a b ->
              let eq = prec = 1 in
              let r = if a.r = B && b.r = B && eq then B else if eq && (a.r = V || b.r = V) && not (a.r = I || b.r = I) then V else I in
              match eq, a.d, b.d with
              | true, _, Bool c when a.r = B -> Check.excuse_node "are literals in the text of a test" b; if c = (t = "==") then a else app Prims.not_ [ a ]
              | _ -> app (Prims.op ~prec "cmpint" ("%0 " ^ t ^ " %1") [ r; r ] B) [ a; b ])
      | `Floats -> app (Prims.op ~prec "cmpfloat" ("%0 " ^ t ^ " %1") [ F; F ] B) xs
      | `Boxed -> app (Prims.op ~prec ~eff:Prims.looks "cmpboxed" ("%0.j(vm) " ^ t ^ " %1.j(vm)") [ V; V ] B) xs
      | `Strings -> (
          match name, orig with
          | ("%equal" | "%notequal"), ([ _; Some { exp_desc = Texp_constant (Const_string (s, _, _)); _ } ] | [ Some { exp_desc = Texp_constant (Const_string (s, _, _)); _ }; _ ]) ->
              let right = match orig with [ _; Some { exp_desc = Texp_constant (Const_string _); _ } ] -> true | _ -> false in
              let a, literal = two (fun a b -> if right then a, b else b, a) in
              Check.excuse_node "are literals in the text of a test" literal;
              let e = { (str_equal (coerce V a) s) with loc } in
              if name = "%equal" then e else app Prims.not_ [ e ]
          | "%equal", _ -> app (Prims.op ~eff:Prims.reads "streq" "vm.str_equal(%0, %1)" [ V; V ] B) xs
          | "%notequal", _ -> app (Prims.op ~prec:9 ~eff:Prims.reads "strne" "!vm.str_equal(%0, %1)" [ V; V ] B) xs
          | _ -> app (Prims.op ~prec ~eff:Prims.reads "strcmp" ("vm.str_compare(%0, %1) " ^ t ^ " 0") [ V; V ] B) xs)
      | `Any ->
          let n = match name with "%equal" -> "equal" | "%notequal" -> "equal" | "%lessthan" -> "less" | "%lessequal" -> "less_equal" | "%greaterthan" -> "greater" | _ -> "greater_equal" in
          let e = app (Prims.op ~eff:(Prims.fails Prims.reads) n (Printf.sprintf "vm.%s(%%0, %%1)" n) [ V; V ] B) xs in
          if name = "%notequal" then app Prims.not_ [ e ] else e)
  | "%compare" -> (
      match compare_kind () with
      | `Ints -> two (fun a b -> app (Prims.op "cmp" "V.cmp(%0, %1)" [ I; I ] I) [ a; b ])
      | `Floats -> app (Prims.op "cmpf" "V.cmp_float(%0, %1)" [ F; F ] I) xs
      | `Boxed -> app (Prims.op ~eff:Prims.looks "cmpj" "V.cmp(%0.j(vm), %1.j(vm))" [ V; V ] I) xs
      | `Strings -> app (Prims.op ~eff:Prims.reads "cmps" "vm.str_compare(%0, %1)" [ V; V ] I) xs
      | `Any -> app (Prims.op ~eff:(Prims.fails Prims.reads) "compare" "vm.compare(%0, %1)" [ V; V ] I) xs)
  | "%array_length" -> app (Prims.op ~eff:Prims.looks "alen" "vm.size(%0)" [ V ] I) xs
  | "%array_safe_get" | "%array_unsafe_get" | "%obj_field" -> (
      let safe = name = "%array_safe_get" in
      match typ 0 with
      | Some t when array_kind env t = Lambda.Pfloatarray -> app (Prims.op ~eff:(if safe then Prims.fails Prims.reads else Prims.reads) "agetf" (if safe then "vm.float_at(%0, %1)" else "vm.fget(%0, %1)") [ V; I ] F) xs
      | Some t when name <> "%obj_field" && array_kind env t <> Lambda.Pgenarray ->
          app (Prims.op ~eff:(if safe then Prims.fails Prims.reads else Prims.reads) "aget" (if safe then "vm.at(%0, %1)" else "vm.get(%0, %1)") [ V; I ] V) xs
      | _ -> app (Prims.op ~eff:(if safe then { (Prims.fails Prims.reads) with gc = true } else { Prims.reads with gc = true }) "aget" (if safe then "vm.aget(%0, %1, sp)" else "vm.aget_u(%0, %1, sp)") [ V; I ] V) xs)
  | "%array_safe_set" | "%array_unsafe_set" | "%obj_set_field" -> (
      let safe = name = "%array_safe_set" in
      let e = if safe then Prims.fails Prims.writes else Prims.writes in
      match typ 0 with
      | Some t when array_kind env t = Lambda.Pfloatarray -> app (Prims.op ~eff:e "asetf" (if safe then "vm.set_float(%0, %1, %2)" else "vm.fset(%0, %1, %2)") [ V; I; F ] U) xs
      | Some t when name <> "%obj_set_field" && array_kind env t <> Lambda.Pgenarray -> app (Prims.op ~eff:e "aset" (if safe then "vm.set_at(%0, %1, %2)" else "vm.put_at(%0, %1, %2)") [ V; I; V ] U) xs
      | _ -> app (Prims.op ~eff:e "aset" (if safe then "vm.aset(%0, %1, %2)" else "vm.aset_u(%0, %1, %2)") [ V; I; V ] U) xs)
  | "%loc_LOC" | "%loc_FILE" | "%loc_LINE" | "%loc_POS" | "%loc_MODULE" | "%loc_FUNCTION" ->
      let file, line, char = Location.get_pos_info loc.Location.loc_start in
      let last = loc.Location.loc_end.Lexing.pos_cnum - loc.Location.loc_start.Lexing.pos_cnum + char in
      let c =
        match name with
        | "%loc_LOC" -> Cstr (Printf.sprintf "File %S, line %d, characters %d-%d" file line char last)
        | "%loc_FILE" -> Cstr file
        | "%loc_LINE" -> Cint line
        | "%loc_POS" -> Cblock (0, [ Cstr file; Cint line; Cint char; Cint last ])
        | "%loc_MODULE" -> Cstr st.src.Load.uname
        | _ -> Cstr (match st.src.Load.tree with Cmt_format.Implementation t -> Compiler.function_name ~imports:st.src.Load.imports st.src.Load.uname t loc | _ -> assert false)
      in
      if xs = [] then mk ~loc V (Const c) else block 0 (mk V (Const c) :: xs)
  | "%big_endian" | "%ostype_win32" | "%ostype_cygwin" -> after (mk ~loc B (Bool false))
  | "%ostype_unix" -> after (mk ~loc B (Bool true))
  | "%backend_type" -> after (mk ~loc V (Const (Cint 0)))
  | "%word_size" -> after (mk ~loc I (Int 64))
  | "%int_size" -> after (mk ~loc I (Int 63))
  | "%max_wosize" -> after (mk ~loc I (Int ((1 lsl 54) - 1)))
  | "%frame_pointers" -> mk ~loc B (Bool false)
  | "%sys_argv" -> after (app (Prims.extern "caml_sys_argv" 1) [ unit_ ])
  | "%poll" -> after unit_
  | "%int_as_pointer" -> List.hd xs
  | "%lazy_force" -> force st loc (coerce V (List.hd xs))
  | "%atomic_load_loc" | "%atomic_exchange_loc" | "%atomic_cas_loc" | "%atomic_fetch_add_loc" ->
      (* A place is a pair: the block and the number of the field. *)
      let field = Hashtbl.find Prims.table (String.sub name 0 (String.length name - 3) ^ "field") in
      let place, rest = List.hd xs, List.tl xs in
      ( match place.d with
      | Block (0, "", [ a; k ]) -> Check.excuse_node dissolved place; app field (a :: k :: rest)
      | _ -> bind ~name:"place" (coerce V place) (fun p -> app field (Prims.field 0 p :: Prims.field 1 p :: rest)))
  | ("%lslint" | "%lsrint" | "%asrint") when (match xs, orig with _, [ _; Some e ] when is_opaque e -> false | [ _; b ], _ -> ( match fixed_int b with Some n -> n < 0 || n >= 63 | None -> false) | _ -> false) ->
      (* Where the result is needed without its tag, OCaml's native compiler makes one shift of this one and the one that removes
         the tag, by 64 for 63, and the processor does nothing then: [float_of_int (3 lsr 63)] is 7 in native code and 0 in
         bytecode. [programs.txt] names the places where the result keeps its tag. *)
      let place = Printf.sprintf "%s:%d" (Filename.basename loc.Location.loc_start.pos_fname) loc.Location.loc_start.pos_lnum in
      if Hashtbl.mem known_shifts place then app (Hashtbl.find Prims.table name) xs
      else (refuse loc "a shift by 63 or more, which OCaml's native compiler does not always do as it is defined"; app (Hashtbl.find Prims.table name) xs)
  | _ when Hashtbl.mem Prims.table name -> app (Hashtbl.find Prims.table name) xs
  | _ when name.[0] = '%' -> Hashtbl.replace Prims.missing name (); app (Prims.op ~eff:any "absent" (Printf.sprintf "vm.absent(\"%s\", [%s])" name (String.concat ", " (List.mapi (fun i _ -> "%" ^ string_of_int i) xs))) (List.map (fun _ -> V) xs) V) xs
  | _ ->
      let o = Prims.extern name (List.length xs) in
      (* An argument of type unit is not passed. *)
      let keep = if List.length o.args = List.length xs then xs else List.filter (fun (x : exp) -> x.r <> U) xs in
      if List.length keep <> List.length o.args then bug loc ("the runtime has other parameters for " ^ name);
      if List.length o.args = List.length xs || List.for_all (fun (x : exp) -> x.r <> U || x.d = Unit) xs then app o keep
      else begin
        (* It does something. All arguments are evaluated from right to left. *)
        let vs = List.map (fun (x : exp) -> if x.r = U || simple x then None, x else let v = var "t" x.r in Some v, x) xs in
        let given = List.filter_map (fun (v, (x : exp)) -> match v with Some v -> Some (v_of v) | None -> if x.r = U then None else Some x) vs in
        List.fold_left (fun k (v, (x : exp)) -> match v with Some v -> mk ~loc k.r (Let (v, x, k)) | None -> if x.r = U then seq x k else k) (app o given) vs
      end

(** Looks whether a lazy value has been computed, and calls [CamlinternalLazy] if not. *)
and force st loc x =
  bind ~name:"l" x (fun x ->
      let f = match resolve_value st Env.empty (Path.Pdot (Path.Pident (Ident.create_persistent "CamlinternalLazy"), "force_lazy_block")) with Fun f -> f | _ -> assert false in
      let ready = Prims.app (Prims.op ~eff:Prims.reads "forced" "vm.forced(%0)" [ V ] B) [ x ] in
      let value = Prims.app (Prims.op ~eff:Prims.reads "forced_value" "vm.forced_value(%0)" [ V ] V) [ x ] in
      mk ~loc V (If (ready, value, coerce V (direct loc f [ x ]))))

(** A primitive used as a value: a function around it. *)
and prim_value st cx loc env path (p : Primitive.description) ty =
  let rec go ty n = if n = 0 then [], Some ty else match (let env = Load.env env in try Typeopt.is_function_type env ty with Not_found | Ctype.Cannot_expand -> None) with Some (a, r) -> let l, r = go r (n - 1) in a :: l, r | None -> [], None in
  let types, res = go ty p.prim_arity in
  if p.prim_arity = 0 then prim_exp st cx loc env path p [] res [] []
  else begin
    let base = Names.ident (type_name path) in
    let f = new_fn st cx ~stub:true (fresh_name st cx.prefix (owner_name cx base)) loc in
    let reprs = List.init p.prim_arity (fun i -> match List.nth_opt types i with Some t -> repr_of env t | None -> V) in
    f.params <- List.mapi (fun i r -> var (Printf.sprintf "a%d" (i + 1)) r) reprs;
    let args = List.map v_of f.params in
    let b = prim_exp st cx loc env path p types res args (List.map (fun _ -> None) args) in
    f.ret <- (match res with Some t -> repr_of env t | None -> b.r);
    f.body <- coerce f.ret b;
    f.valued <- true;
    finish st f;
    mk ~loc V (FnVal f)
  end

(* ---------------------------------------------------------------- modules as values *)

and value_exp st cx loc env path = function
  | Val x -> coerce V { x with loc }
  | Fun f -> f.valued <- true; mk ~loc V (FnVal f)
  | Ext p -> (
      (* Its type at this place is in the signature that asks for it. *)
      match path with
      | path, Some ty -> prim_value st cx loc env path p ty
      | path, None -> prim_value st cx loc env path p (Btype.newgenvar ()))

(** The block of a module, with the parts that a signature asks for. *)
and module_block st cx loc env mv mty =
  match force_module mv with
  | Later _ -> assert false
  | Dyn (e, None) -> e
  | Dyn (e, Some l) -> (
      match signature_of env mty with
      | None -> bug loc "no signature for a module"
      | Some sg ->
          if same_parts (runtime_parts l.lsg) (runtime_parts sg) then e
          else
            bind ~name:"m" e (fun e ->
                let part = function
                  | `Mod, n, Some (`M (md : Types.module_declaration)) -> module_block st cx loc (Env.add_signature sg (Load.env env)) (dyn_part l e n) md.md_type
                  | k, n, _ -> Prims.field (position k n l.lsg) e
                in
                mk ~loc V (Block (0, "", List.map part (runtime_parts sg)))))
  | Fct f ->
      (* Whoever takes it apart goes by the type. *)
      (match (let env = Load.env env in try Mtype.scrape env mty with Not_found -> mty), f.gives with
      | Mty_functor (_, r), Some l -> ( match signature_of env r with Some sg when same_parts (runtime_parts l.lsg) (runtime_parts sg) -> () | _ -> bug loc "functor in a block with another signature")
      | _ -> ());
      f.code_.valued <- true;
      mk ~loc V (FnVal f.code_)
  | Struct m -> (
      match signature_of env mty with
      | None -> bug loc ("no signature for the module " ^ m.prefix)
      | Some sg ->
          let part = function
            | `Val, n, Some (`V d) -> (
                match Hashtbl.find_opt m.vals n with
                | Some v -> value_exp st cx loc env (Path.Pident (Ident.create_local n), Some d.val_type) v
                | None -> bug loc (m.prefix ^ " has no value " ^ n))
            | `Ext, n, _ -> ( match Hashtbl.find_opt m.exts n with Some e -> e | None -> bug loc (m.prefix ^ " has no constructor " ^ n))
            | `Mod, n, Some (`M (md : Types.module_declaration)) -> ( match Hashtbl.find_opt m.mods n with Some v -> module_block st cx loc env v md.md_type | None -> bug loc (m.prefix ^ " has no module " ^ n))
            | `Class, _, _ -> mk V (Const (Cint 0))
            | _ -> bug loc "part of a module"
          in
          let env' = Env.add_signature sg (Load.env env) in
          let part x = ignore env'; part x in
          mk ~loc V (Block (0, "module " ^ m.prefix, List.map part (runtime_parts sg))))

and coerce_block st cx loc cc e =
  match cc with
  | Tcoerce_none -> e
  | Tcoerce_structure (l, _) ->
      bind ~name:"m" e (fun e ->
          mk ~loc V
            (Block
               ( 0, "",
                 List.map
                   (function
                     | _, Tcoerce_primitive { pc_desc; pc_type; pc_env; _ } -> prim_value st cx loc pc_env (Path.Pident (Ident.create_local "prim")) pc_desc pc_type
                     | _, Tcoerce_alias (env, path, cc) ->
                         let env = Load.env env in
                         coerce_block st cx loc cc (module_block st cx loc env (resolve_module st env path) (Env.find_module path env).md_type)
                     | i, cc -> coerce_block st cx loc cc (Prims.field i e))
                   l )))
  | _ -> bug loc "coercion of a functor"

and module_exp st cx m target =
  with_module st { cx with static = false } "M" m (fun mv ->
      module_block st cx m.mod_loc m.mod_env mv (match target with Some t -> t | None -> m.mod_type))

(** Evaluates a module where code runs, and goes on with it. *)
and with_module st cx name m (k : modval -> exp) : exp =
  let loc = m.mod_loc in
  match m.mod_desc with
  | Tmod_ident (p, _) -> k (resolve_module st m.mod_env p)
  | Tmod_structure s ->
      let md = new_modul (cx.prefix ^ "." ^ owner_name cx name) in
      items st cx s.str_items (Some md) (fun () -> k (Struct md))
  | Tmod_constraint (a, _, _, cc) -> with_module st cx name a (function
      | Dyn (e, None) when cc <> Tcoerce_none -> bound_block ~name (coerce_block st cx loc cc e) None k
      | mv -> k mv)
  | Tmod_functor _ -> k (Fct (functor_ st cx name m))
  | Tmod_apply _ | Tmod_apply_unit _ -> (let e, l = functor_call st cx m in bound_block ~name e l k)
  | Tmod_unpack (e, _) -> bound_block ~name (coerce V (exp st cx e)) None k

and bound_block ?(name = "m") e l k =
  match e.d with
  | Var _ | Glob _ -> k (Dyn (e, l))
  | _ ->
      let v = var name V in
      let b = k (Dyn (mk V (Var v), l)) in
      mk ~loc:b.loc b.r (Let (v, e, b))

and same_parts a b = List.length a = List.length b && List.for_all2 (fun (k, n, _) (k', n', _) -> k = k' && n = n') a b

and functor_call st cx m : exp * layout option =
  let rec args m acc =
    match m.mod_desc with
    | Tmod_apply (f, a, cc) -> args f (`Arg (a, cc, f.mod_type, f.mod_env) :: acc)
    | Tmod_apply_unit f -> args f (`Unit :: acc)
    | Tmod_constraint (f, _, Tmodtype_implicit, Tcoerce_none) -> args f acc
    | _ -> m, acc
  in
  let f, l = args m [] in
  (* [wants]: the layout that the functor was written for, if it is known. *)
  let arg wants = function
    | `Unit -> mk V (Const (Cint 0))
    | `Arg (a, cc, fty, fenv) ->
        with_module st { cx with static = false; path = None } "A" a (fun mv ->
            let param = match (let env = Load.env fenv in try Mtype.scrape env fty with Not_found -> fty) with Mty_functor (Named (_, t), _) -> Some t | _ -> None in
            match mv, wants with
            | Dyn (e, None), None -> coerce_block st cx a.mod_loc cc e
            | Dyn (e, None), Some w ->
                let e = coerce_block st cx a.mod_loc cc e in
                let given = Option.bind param (layout_of fenv) in
                if given = None then bug a.mod_loc "type of an argument" else module_block st cx a.mod_loc w.lenv (Dyn (e, given)) (Mty_signature w.lsg)
            | mv, Some w -> module_block st cx a.mod_loc w.lenv mv (Mty_signature w.lsg)
            | mv, None -> module_block st cx a.mod_loc a.mod_env mv (Option.value ~default:a.mod_type param))
  in
  let result = ref None in
  let e =
    with_module st (nowhere cx) "F" f (function
      | Fct g ->
          if List.length g.takes = List.length l then result := g.gives;
          call m.mod_loc (mk V (FnVal g.code_)) (List.mapi (fun i a -> arg (Option.join (List.nth_opt g.takes i)) a) l)
      | Dyn (e, _) -> generic m.mod_loc e (List.map (arg None) l)
      | Struct _ | Later _ -> bug m.mod_loc "functor")
  in
  e, !result

and functor_ st cx name m =
  let fname = fresh_name st cx.prefix (owner_name cx (Names.ident name)) in
  let f = new_fn st cx fname m.mod_loc in
  let path = ref cx.path in
  let rec go m =
    match m.mod_desc with
    | Tmod_functor (p, body) ->
        path := (match p with Unit -> None | Named (id, _, _) -> Option.map (fun f -> Path.Papply (f, Pident (match id with Some id -> id | None -> Ident.create_local "_"))) !path);
        let v =
          match p with
          | Unit -> var "u" V, None
          | Named (id, _, t) ->
              let l = layout_of t.mty_env t.mty_type in
              let v = var (match id with Some id -> Ident.name id | None -> "u") V in
              Option.iter (fun id -> Hashtbl.replace st.imods (key id) (Dyn (v_of v, l))) id;
              v, l
        in
        let vs, body = go body in
        v :: vs, body
    | _ -> [], m
  in
  let ps, body = go m in
  f.params <- List.map fst ps;
  let cx' = { prefix = f.fname; owner = ""; static = false; path = !path } in
  let rec plain m = match m.mod_desc with Tmod_constraint (m, _, _, _) -> plain m | d -> d in
  f.body <-
    (match plain body with
    | Tmod_structure s ->
        let md = new_modul f.fname in
        items st cx' s.str_items (Some md) (fun () -> module_block st cx' body.mod_loc body.mod_env (Struct md) body.mod_type)
    | _ -> module_exp st cx' body None);
  finish st f;
  { code_ = f; takes = List.map snd ps; gives = layout_of body.mod_env body.mod_type }

(* ---------------------------------------------------------------- structures where code runs *)

and export into kind id v =
  match into with
  | None -> ()
  | Some (m : modul) -> (
      let n = Ident.name id in
      match kind, v with
      | `Val, `Val v -> Hashtbl.replace m.vals n v
      | `Mod, `Mod v -> Hashtbl.replace m.mods n v
      | `Ext, `Ext v -> Hashtbl.replace m.exts n v
      | `Class, `Class v -> Hashtbl.replace m.classes n v
      | _ -> assert false)

and export_vals st into ids = List.iter (fun id -> match Hashtbl.find_opt st.ivals (key id) with Some v -> export into `Val id (`Val v) | None -> ()) ids

(** Makes the parts of a module known under the identifiers that a signature gives them. *)
and import st env into mv q sg =
  let mv = force_module mv in
  List.iter
    (fun it ->
      let id = signature_item_id it in
      let n = Ident.name id in
      let pos kind =
        match q with
        | Some sg0 -> position kind n sg0
        | None -> position kind n sg
      in
      match it with
      | Sig_value (_, { val_kind = Val_prim p; _ }, _) ->
          let v = match mv with Struct m -> (try Hashtbl.find m.vals n with Not_found -> Ext p) | _ -> Ext p in
          Hashtbl.replace st.ivals (key id) v;
          export into `Val id (`Val v)
      | Sig_value _ ->
          let v = match mv with Struct m -> (try Hashtbl.find m.vals n with Not_found -> failwith ("include: no value " ^ m.prefix ^ "." ^ n)) | Dyn (e, _) -> Val (Prims.field (pos `Val) e) | Fct _ | Later _ -> assert false in
          Hashtbl.replace st.ivals (key id) v;
          export into `Val id (`Val v)
      | Sig_typext _ ->
          let v = match mv with Struct m -> Hashtbl.find m.exts n | Dyn (e, _) -> Prims.field (pos `Ext) e | Fct _ | Later _ -> assert false in
          Hashtbl.replace st.iexts (key id) v;
          export into `Ext id (`Ext v)
      | Sig_module (_, pres, (md : Types.module_declaration), _, _) -> (
          let v =
            match mv, pres with
            | Struct m, _ -> Hashtbl.find_opt m.mods n
            | Dyn (e, Some l), Mp_present -> Some (dyn_part l e n)
            | Dyn (e, None), Mp_present -> Some (Dyn (Prims.field (pos `Mod) e, None))
            | Dyn _, Mp_absent -> ( match md.md_type with Mty_alias p -> Some (resolve_module st env p) | _ -> None)
            | (Fct _ | Later _), _ -> assert false
          in
          match v with
          | Some v ->
              Hashtbl.replace st.imods (key id) v;
              export into `Mod id (`Mod v)
          | None -> ())
      | Sig_class _ -> (
          match mv with
          | Struct m -> (
              match Hashtbl.find_opt m.classes n with
              | Some c ->
                  Hashtbl.replace st.iclasses (key id) c;
                  export into `Class id (`Class c)
              | None -> ())
          | _ -> ())
      | Sig_type _ | Sig_modtype _ | Sig_class_type _ -> ())
    sg

and own_signature env mv (m : module_expr) = match mv with Dyn (_, Some l) -> Some l.lsg | Dyn (_, None) -> signature_of env m.mod_type | _ -> None

and extension_name cx id = cx.prefix ^ "." ^ Names.ident (Ident.name id)

(** What [Printexc] calls a constructor: with its module, but as the compiler names that. *)
and shown_name st cx env id =
  match cx.path with
  | None -> Ident.name id
  | Some p ->
      let env = Load.env env in
      let p = Path.Pdot (p, Ident.name id) in
      let better = Printtyp.wrap_printing_env env ~error:true (fun () -> Out_type.rewrite_double_underscore_paths env p) in
      (* The main module of a library did not exist yet when the compiler was at the others, so it could not name them after it. *)
      let known = Path.same p better || (not (Ident.persistent (Path.head better))) || List.mem (Ident.name (Path.head better)) st.src.Load.imports in
      Path.name (if known then better else p)

and items st cx l into (k : unit -> exp) : exp =
  match l with
  | [] -> k ()
  | it :: rest when is_left_out it -> items st cx rest into k
  | it :: rest -> (
      let next () = items st cx rest into k in
      let env = it.str_env in
      match it.str_desc with
      | Tstr_eval (e, _) ->
          let e = coerce U (exp st cx e) in
          let b = next () in
          mk ~loc:b.loc b.r (Seq (e, b))
      | Tstr_value (Nonrecursive, l) -> lets st cx l (fun () -> export_vals st into (let_bound_idents l); next ())
      | Tstr_value (Recursive, l) -> letrec st cx l (fun () -> export_vals st into (let_bound_idents l); next ())
      | Tstr_primitive d ->
          (match d.val_val.val_kind with
          | Val_prim p -> Hashtbl.replace st.ivals (key d.val_id) (Ext p); export into `Val d.val_id (`Val (Ext p))
          | _ -> ());
          next ()
      | Tstr_type (_, ds) -> types st cx it.str_loc ds; next ()
      | Tstr_exception { tyexn_constructor = c; _ } -> extension st cx env into c next
      | Tstr_typext t ->
          let rec go = function [] -> next () | c :: r -> extension st cx env into c (fun () -> go r) in
          go t.tyext_constructors
      | Tstr_module b ->
          with_module st (inside cx b.mb_id) (match b.mb_id with Some id -> Ident.name id | None -> "M") b.mb_expr (fun mv ->
              Option.iter (fun id -> Hashtbl.replace st.imods (key id) mv; export into `Mod id (`Mod mv)) b.mb_id;
              next ())
      | Tstr_include i ->
          with_module st (nowhere cx) "I" i.incl_mod (fun mv ->
              import st env into mv (own_signature env mv i.incl_mod) i.incl_type;
              next ())
      | Tstr_open o -> (
          match o.open_expr.mod_desc with
          | Tmod_ident _ -> next ()
          | _ -> with_module st (nowhere cx) "O" o.open_expr (fun mv -> import st env None mv (own_signature env mv o.open_expr) o.open_bound_items; next ()))
      | Tstr_class l -> List.iter (fun (c, _) -> class_ st cx into (fun _ _ -> ()) c) l; next ()
      | Tstr_modtype _ | Tstr_class_type _ | Tstr_attribute _ -> next ()
      | Tstr_recmodule _ -> bug it.str_loc "recursive modules")

and extension st cx env into c next =
  match c.ext_kind with
  | Text_rebind (p, _) ->
      let e = resolve_ext st env p in
      Hashtbl.replace st.iexts (key c.ext_id) e;
      export into `Ext c.ext_id (`Ext e);
      next ()
  | Text_decl _ ->
      let v = var (Ident.name c.ext_id) V in
      let e = v_of v in
      Hashtbl.replace st.iexts (key c.ext_id) e;
      export into `Ext c.ext_id (`Ext e);
      let b = next () in
      mk ~loc:b.loc b.r (Let (v, Prims.app (Prims.op ~eff:Prims.allocs "extension" "vm.extension(%0, sp)" [ V ] V) [ str_const (shown_name st cx env c.ext_id) ], b))

(* ---------------------------------------------------------------- types *)

(** Blood constants for the constructors and labels of a type, below its text. *)
and types st cx loc (ds : type_declaration list) =
  let consts = ref [] in
  let unit_ = st.src.Load.uname in
  let type_path id = Option.value ~default:[ ""; Ident.name id ] (Hashtbl.find_opt st.tpaths (key id)) in
  let name ty n =
    let n = Names.ident n in
    let free s = not (Hashtbl.mem st.used s) && not (Hashtbl.mem st.later s) in
    let s = cx.prefix ^ "." ^ n in
    let s = if free s then s else let s = cx.prefix ^ "." ^ Names.ident ty ^ "." ^ n in if free s then s else s ^ "_" ^ string_of_int (fresh ()) in
    Hashtbl.replace st.used s ();
    s
  in
  List.iter
    (fun d ->
      let ty = Ident.name d.typ_id in
      match d.typ_type.type_kind with
      | Type_variant (_, Variant_regular) when (match d.typ_type.type_manifest with Some t -> ( match get_desc t with Tconstr (p, _, _) -> Path.same p Predef.path_list || Path.same p Predef.path_option | _ -> false) | None -> false) ->
          (* Another name for a type that every program knows. *)
          List.iter (fun (path, n, u, k) -> Hashtbl.replace by_uid u (n, k); Hashtbl.replace by_place (unit_, path, n) (n, k)) (parts_of_type (type_path d.typ_id) d.typ_type.type_kind)
      | k ->
          let path = type_path d.typ_id in
          let outside = List.length path - 1 in
          List.iter
            (fun (p, n, u, k) ->
              let s = name (String.concat "." (List.filteri (fun i _ -> i >= outside) p)) n in
              Hashtbl.replace by_uid u (s, k);
              Hashtbl.replace by_place (unit_, p, n) (s, k);
              consts := Printf.sprintf "pub const %s: u64 = %d" s k :: !consts)
            (parts_of_type path k))
    ds;
  if ds <> [] then add_lines st loc (List.rev !consts)

and add_lines st at l =
  (* The type goes before the functions that are being made. *)
  let p = st.pending in
  st.pending <- [];
  add st at (Lines l);
  st.pending <- p

(* ---------------------------------------------------------------- classes *)

and self_of st env p = match resolve_value st env p with Val x -> x | _ -> assert false

and ivar st = function
  | Path.Pident id -> (try Hashtbl.find st.svars (key id) with Not_found -> failwith ("unbound instance variable " ^ key id))
  | p -> failwith ("path of an instance variable: " ^ Path.name p)

and send st cx loc env o m args =
  match m with
  | Tmeth_name n -> mk ~loc V (Send (coerce V (exp st cx o), n, List.map (coerce V) args))
  | Tmeth_val id ->
      let n = try Hashtbl.find st.smeths (key id) with Not_found -> bug loc "method of the object itself" in
      mk ~loc V (Send (coerce V (exp st cx o), n, List.map (coerce V) args))
  | Tmeth_ancestor (id, self) ->
      (* It is known which function this is. *)
      Check.explain called o;
      let f = try Hashtbl.find st.ameths (key id) with Not_found -> bug loc "method of an ancestor" in
      call loc f (self_of st env self :: args)

(** Goes through the fields of a class: its methods, its instance variables, and what a new object [self] has to do.
    [made] is called with each method that is new. *)
and class_fields st cx (s : class_structure) (self : exp) made =
  Check.see_all s.cstr_self;
  Types.Meths.iter (fun n id -> Hashtbl.replace st.smeths (key id) n) s.cstr_meths;
  let meths = ref [] and ivars = ref [] and init = ref [] in
  (* A method keeps its place when it gets another meaning. *)
  let add_meth (n, e) = meths := if List.mem_assoc n !meths then List.map (fun (m, x) -> m, if m = n then e else x) !meths else !meths @ [ n, e ] in
  let add_ivar n = if not (List.mem n !ivars) then ivars := !ivars @ [ n ] in
  List.iter
    (fun f ->
      match f.cf_desc with
      | Tcf_inherit (_, cl, _, vals, ms) ->
          let c = parent st cl in
          List.iter (fun (n, id) -> Option.iter (Hashtbl.replace st.ameths (key id)) (List.assoc_opt n c.meths)) ms;
          List.iter (fun (n, id) -> Hashtbl.replace st.svars (key id) n) vals;
          List.iter add_meth c.meths;
          List.iter add_ivar c.ivars;
          Option.iter (fun g -> init := direct f.cf_loc g [ self ] :: !init) c.init
      | Tcf_val (n, _, id, k, _) -> (
          Hashtbl.replace st.svars (key id) n.txt;
          add_ivar n.txt;
          match k with
          | Tcfk_concrete (_, e) -> init := mk ~loc:f.cf_loc U (SetIvar (self, n.txt, coerce V (exp st cx e))) :: !init
          | Tcfk_virtual _ -> ())
      | Tcf_method (n, _, Tcfk_concrete (_, e)) ->
          let g = method_ st cx n.txt f.cf_loc e in
          add_meth (n.txt, mk V (FnVal g));
          made f.cf_loc g
      | Tcf_method (_, _, Tcfk_virtual _) | Tcf_constraint _ | Tcf_attribute _ -> ()
      | Tcf_initializer _ -> bug f.cf_loc "initializer")
    s.cstr_fields;
  !meths, !ivars, List.rev !init

and parent st cl =
  match cl.cl_desc with
  | Tcl_ident (p, _, _) ->
      let c = resolve_class st cl.cl_env p in
      if not c.plain then bug cl.cl_loc "a class with parameters is inherited";
      c
  | Tcl_constraint (c, _, _, _, _) | Tcl_open (_, c) -> parent st c
  | _ -> bug cl.cl_loc "this form of a class cannot be inherited"

(** A method is a function that takes the object first. *)
and method_ st cx name loc e =
  match e.exp_desc with
  | Texp_function ([ { fp_kind = Tparam_pat p; _ } ], Tfunction_body b) ->
      Check.explain with_name e;
      Check.see_all p;
      (match b.exp_desc with Texp_function _ -> Check.explain with_name b | _ -> ());
      let f = new_fn st cx (fresh_name st cx.prefix (Names.ident name)) loc in
      let self = var "self" V in
      List.iter (fun id -> Hashtbl.replace st.ivals (key id) (Val (v_of self))) (pat_bound_idents p);
      let ps, body = match b.exp_desc with Texp_function (ps, body) -> ps, body | _ -> [], Tfunction_body b in
      prepare ~self st f e.exp_env e.exp_type ps body;
      let short = String.sub f.fname (String.length cx.prefix + 1) (String.length f.fname - String.length cx.prefix - 1) in
      f.valued <- true;
      f.ftype <- type_text b.exp_env b.exp_type;
      fill ~self:true ~whole:e.exp_loc st { cx with owner = short } f ps body;
      finish st f;
      f
  | _ -> bug loc "method"

(** Makes an object, and lets it do what it has to do first. *)
and new_object loc self (meths, ivars, init) =
  let o = mk ~loc V (Object (mk V (Methods meths), ivars)) in
  if init = [] then o else mk ~loc V (Let (self, o, List.fold_right seq init (v_of self)))

and object_ st cx loc name (s : class_structure) =
  let owner = match name with Some n -> owner_name cx (Names.ident n) | None when cx.owner <> "" -> cx.owner | None -> "object" in
  let cx' = { prefix = cx.prefix ^ "." ^ owner; owner = ""; static = false; path = None } in
  let self = var "self" V in
  new_object loc self (class_fields st cx' s (v_of self) (fun _ _ -> ()))

and class_ st cx into made (c : class_declaration) =
  let cx' = { prefix = cx.prefix ^ "." ^ Names.ident c.ci_id_name.txt; owner = ""; static = false; path = None } in
  let own name =
    let f = new_fn st cx' (fresh_name st cx'.prefix name) c.ci_loc in
    { f with ftype = "" }
  in
  (* The parameters of a class are instance variables of its objects. *)
  let rec open_ cl =
    match cl.cl_desc with
    | Tcl_structure s -> [], s
    | Tcl_constraint (cl, _, _, _, _) | Tcl_open (_, cl) -> open_ cl
    | Tcl_fun (_, ({ pat_desc = Tpat_var (id, _, _) | Tpat_alias ({ pat_desc = Tpat_any; _ }, id, _, _, _); pat_env; pat_type; _ } as p), vals, cl, _) ->
        Check.see_all p;
        let v = var (Ident.name id) (repr_of pat_env pat_type) in
        let n = Ident.name id ^ "_of_" ^ c.ci_id_name.txt in
        List.iter (fun (id, e) -> Check.explain "are parameters of classes" e; Hashtbl.replace st.svars (key id) n) vals;
        Hashtbl.replace st.ivals (key id) (Val (if v.vrepr = U then unit_ else v_of v));
        let l, s = open_ cl in
        (n, v) :: l, s
    | _ -> bug cl.cl_loc "this form of a class"
  in
  let params, s = open_ c.ci_expr in
  let self = var "self" V in
  let meths, ivars, init = class_fields st cx' s (v_of self) made in
  let init_fn =
    if init = [] then None
    else begin
      let f = own "init" in
      f.params <- [ self ];
      f.ret <- U;
      f.body <- List.fold_right seq init unit_;
      finish st f;
      made c.ci_loc f;
      Some f
    end
  in
  let make =
    if c.ci_virt = Virtual then None
    else begin
      let f = own "new" in
      let self = var "self" V in
      let first = List.map (fun (n, v) -> mk U (SetIvar (v_of self, n, coerce V (v_of v)))) params @ match init_fn with Some g -> [ direct c.ci_loc g [ v_of self ] ] | None -> [] in
      f.params <- List.map snd params;
      f.ret <- V;
      f.body <- new_object c.ci_loc self (meths, List.map fst params @ ivars, first);
      finish st f;
      made c.ci_loc f;
      Some f
    end
  in
  let cls = { meths; ivars = List.map fst params @ ivars; init = init_fn; make; plain = params = [] } in
  Hashtbl.replace st.iclasses (key c.ci_id_class) cls;
  export into `Class c.ci_id_class (`Class cls)

(* ---------------------------------------------------------------- structures at the toplevel *)

let short_of st cx f = ignore st; String.sub f.fname (String.length cx.prefix + 1) (String.length f.fname - String.length cx.prefix - 1)

let new_glob st cx name = { gname = cx.prefix ^ "." ^ toplevel_name st cx.prefix name; gunit = st.src.Load.space; gslot = -1; grepr = V; gused = true }

let rec top_items st cx (into : modul) l =
  let some = Some into in
  List.iter
    (fun it ->
      if not (is_left_out it) then
      let env = it.str_env in
      let at = it.str_loc in
      match it.str_desc with
      | Tstr_eval (e, _) ->
          let n = fresh_name st cx.prefix "do" in
          add st at (Effect (cx.prefix ^ "." ^ n, coerce U (exp st { cx with owner = n } e)))
      | Tstr_value (Nonrecursive, l) -> List.iter (top_binding st cx some) l
      | Tstr_value (Recursive, l) -> top_letrec st cx some at l
      | Tstr_primitive _ | Tstr_type _ | Tstr_modtype _ | Tstr_class_type _ | Tstr_attribute _ -> ignore (items st cx [ it ] some (fun () -> unit_))
      | Tstr_exception { tyexn_constructor = c; _ } -> top_extension st cx env some at c
      | Tstr_typext t -> List.iter (top_extension st cx env some at) t.tyext_constructors
      | Tstr_module b -> (
          let name = match b.mb_id with Some id -> Ident.name id | None -> "M" in
          let cx = inside cx b.mb_id in
          let mv = if b.mb_presence = Mp_absent then Later (fun () -> top_module st cx name b.mb_expr) else top_module st cx name b.mb_expr in
          Option.iter (fun id -> Hashtbl.replace st.imods (key id) mv; export some `Mod id (`Mod mv)) b.mb_id)
      | Tstr_include i ->
          let mv = top_module st (nowhere cx) "I" i.incl_mod in
          import st env some mv (own_signature env mv i.incl_mod) i.incl_type
      | Tstr_open o -> (
          match o.open_expr.mod_desc with
          | Tmod_ident _ -> ()
          | _ ->
              (* The native compiler treats what stands in it like the rest of the module. *)
              let mv = top_module st (match o.open_expr.mod_desc with Tmod_structure _ -> cx | _ -> nowhere cx) "O" o.open_expr in
              import st env None mv (own_signature env mv o.open_expr) o.open_bound_items)
      | Tstr_class l ->
          List.iter
            (fun ((c : class_declaration), _) ->
              (* The head of the class, up to its first method, is shown as it is. *)
              let rec fields cl = match cl.cl_desc with Tcl_structure s -> s.cstr_fields | Tcl_constraint (cl, _, _, _, _) | Tcl_open (_, cl) | Tcl_fun (_, _, _, cl, _) -> fields cl | _ -> [] in
              let first = List.find_opt (fun f -> match f.cf_desc with Tcf_method (_, _, Tcfk_concrete _) -> true | _ -> false) (fields c.ci_expr) in
              add st { c.ci_loc with loc_end = (match first with Some f -> f.cf_loc.loc_start | None -> c.ci_loc.loc_end) } (Lines []);
              class_ st cx some
                (fun loc f ->
                  st.pending <- List.filter (fun g -> g != f) st.pending;
                  add st (if f.fname = cx.prefix ^ "." ^ Names.ident c.ci_id_name.txt ^ ".new" || f.fname = cx.prefix ^ "." ^ Names.ident c.ci_id_name.txt ^ ".init" then Location.none else loc) (Function f))
                c)
            l
      | Tstr_recmodule l -> top_recmodule st cx some at l)
    l

(** Recursive modules, as Translmod compiles them: a module that has only functions is a block first, which the others can
    refer to, and its functions come into the block when all are there. The others must not refer to a later one. *)
and top_recmodule st cx into at l =
  let library name = match resolve_value st Env.empty (Path.Pdot (Path.Pident (Ident.create_persistent "CamlinternalMod"), name)) with Fun f -> f | _ -> assert false in
  let rec shape env mty =
    match signature_of env mty with
    | None -> raise Exit
    | Some sg ->
        let env = Env.add_signature sg (Load.env env) in
        Cblock (0, [ Cblock (0, List.map (part env) (runtime_parts sg)) ])
  and part env = function
    | `Val, _, Some (`V (d : Types.value_description)) -> (
        match get_desc (Ctype.expand_head env d.val_type) with
        | Tarrow _ -> Cint 0
        | Tconstr (p, _, _) when Path.same p Predef.path_lazy_t -> Cint 1
        | _ -> raise Exit)
    | `Mod, _, Some (`M (md : Types.module_declaration)) -> shape env md.md_type
    | _ -> raise Exit
  in
  let l =
    List.map
      (fun b ->
        let id = match b.mb_id with Some id -> id | None -> bug at "recursive module without a name" in
        let m = b.mb_expr in
        let s = try Some (shape m.mod_env m.mod_type) with Exit -> None in
        let block =
          Option.map
            (fun s ->
              let file, line, char = Location.get_pos_info m.mod_loc.Location.loc_start in
              let g = new_glob st cx (Names.ident (Ident.name id) ^ "_rec") in
              add st m.mod_loc (Global (g, coerce V (direct m.mod_loc (library "init_mod") [ mk V (Const (Cblock (0, [ Cstr file; Cint line; Cint char ]))); mk V (Const s) ])));
              Hashtbl.replace st.imods (key id) (Dyn (mk V (Glob g), layout_of m.mod_env m.mod_type));
              s, g)
            s
        in
        id, b, block)
      l
  in
  let define id b k =
    let m = b.mb_expr in
    let mv = top_module st (inside cx (Some id)) (Ident.name id) m in
    k m mv;
    fun () -> Hashtbl.replace st.imods (key id) mv; export into `Mod id (`Mod mv)
  in
  List.iter (fun (id, b, block) -> if block = None then define id b (fun _ _ -> ()) ()) l;
  let last =
    List.filter_map
      (fun (id, b, block) ->
        Option.map
          (fun (s, g) ->
            define id b (fun m mv ->
                let n = fresh_name st cx.prefix "do" in
                add st m.mod_loc (Effect (cx.prefix ^ "." ^ n, coerce U (direct m.mod_loc (library "update_mod") [ mk V (Const s); mk V (Glob g); module_block st cx m.mod_loc m.mod_env mv m.mod_type ])))))
          block)
      l
  in
  List.iter (fun f -> f ()) last

(** A module at the toplevel: its parts get names of their own. *)
and top_module st cx name m : modval =
  let loc = m.mod_loc in
  match m.mod_desc with
  | Tmod_ident (p, _) -> resolve_module st m.mod_env p
  | Tmod_structure s ->
      let prefix = cx.prefix ^ "." ^ fresh_name st cx.prefix (Names.ident name) in
      let md = new_modul prefix in
      scan st prefix s.str_items;
      top_items st { cx with prefix; owner = ""; static = true } md s.str_items;
      Struct md
  | Tmod_constraint (a, _, _, cc) -> (
      match top_module st cx name a with
      | Dyn (e, None) when cc <> Tcoerce_none -> top_block st cx name loc (coerce_block st cx loc cc e) None
      | mv -> mv)
  | Tmod_functor _ ->
      let f = functor_ st cx name m in
      st.pending <- List.filter (fun g -> g != f.code_) st.pending;
      add st loc (Function f.code_);
      Fct f
  | Tmod_apply _ | Tmod_apply_unit _ -> (let e, l = functor_call st { cx with owner = Names.ident name } m in top_block st cx name loc e l)
  | Tmod_unpack (e, _) -> top_block st cx name loc (coerce V (exp st { cx with owner = Names.ident name } e)) None

and top_block st cx name loc e l =
  let g = { (new_glob st cx (Names.ident name)) with grepr = V } in
  add st loc (Global (g, e));
  Dyn (mk V (Glob g), l)

and top_extension st cx env into at c =
  match c.ext_kind with
  | Text_rebind (p, _) ->
      let e = resolve_ext st env p in
      Hashtbl.replace st.iexts (key c.ext_id) e;
      export into `Ext c.ext_id (`Ext e)
  | Text_decl _ ->
      let n = cx.prefix ^ "." ^ toplevel_name st cx.prefix (Ident.name c.ext_id) in
      let d = { xname = n; xtext = shown_name st cx env c.ext_id; xunit = st.src.Load.uname } in
      let e = mk V (Named (n, mk V (Const (Cexn d)))) in
      Hashtbl.replace st.iexts (key c.ext_id) e;
      export into `Ext c.ext_id (`Ext e);
      add st at (Exn d)

and top_binding st cx into b =
  let at = b.vb_loc in
  let p = b.vb_pat in
  match p.pat_desc with
  | Tpat_var (id, _, _) when is_function b.vb_expr ->
      let f = named_function st cx id b in
      st.pending <- List.filter (fun g -> g != f) st.pending;
      Hashtbl.replace st.ivals (key id) (Fun f);
      export into `Val id (`Val (Fun f));
      add st at (Function f)
  | Tpat_var (id, _, _) ->
      Check.see_pat p;
      let v = top_value st cx at (Ident.name id) (exp st { cx with owner = Names.ident (Ident.name id) } b.vb_expr) (repr_of p.pat_env p.pat_type) in
      Hashtbl.replace st.ivals (key id) v;
      export into `Val id (`Val v)
  | _ when p.pat_desc = Tpat_any || is_unit_pat p ->
      Check.see_pat p;
      let n = fresh_name st cx.prefix "do" in
      add st at (Effect (cx.prefix ^ "." ^ n, coerce U (exp st { cx with owner = n } b.vb_expr)))
  | _ ->
      (* A pattern: all its variables are set by one piece of code. *)
      let ids = pat_bound_idents_full p in
      let n = fresh_name st cx.prefix "do" in
      let gs = List.map (fun (id, _, _, _) -> id, new_glob st cx (Ident.name id)) ids in
      let e =
        lets st { cx with owner = n } [ b ] (fun () ->
            List.fold_right
              (fun (id, g) k ->
                let x = match Hashtbl.find st.ivals (key id) with Val x -> coerce V x | Fun f -> f.valued <- true; mk V (FnVal f) | Ext _ -> assert false in
                seq (mk U (SetGlob (g, x))) k)
              gs unit_)
      in
      add st at (Effect (cx.prefix ^ "." ^ n, e));
      add st Location.none (Slots (List.map snd gs));
      List.iter
        (fun (id, g) ->
          let v = Val (mk V (Glob g)) in
          Hashtbl.replace st.ivals (key id) v;
          export into `Val id (`Val v))
        gs

(** The value of a toplevel name: a constant, another name for something, or computed when the program starts. *)
and top_value st cx at name x r =
  let x = if r = U then x else coerce r x in
  match x.d with
  | FnVal f ->
      (* A primitive or a function that waits for some arguments: it gets the name. *)
      Check.excuse_node with_name x;
      if f.stub then (f.fname <- cx.prefix ^ "." ^ toplevel_name st cx.prefix name; f.stub <- false);
      if List.memq f st.pending then (st.pending <- List.filter (fun g -> g != f) st.pending; add st at (Function f));
      Fun f
  | Named (_, _) -> Check.excuse_node "are other names for constants" x; Val x
  | Unit -> Val unit_
  | Int _ | Bool _ | Char _ | Float _ | Const _ ->
      let n = cx.prefix ^ "." ^ toplevel_name st cx.prefix name in
      add st at (Constant (n, x));
      Val (mk x.r (Named (n, x)))
  | _ ->
      let g = new_glob st cx name in
      add st at (Global (g, coerce V x));
      Val (mk V (Glob g))

and top_letrec st cx into at l =
  let ids = List.map (fun b -> match b.vb_pat.pat_desc with Tpat_var (id, _, _) -> id | _ -> bug b.vb_loc "pattern in let rec") l in
  let bs = List.combine ids l in
  let funs, others = List.partition (fun (_, b) -> is_function b.vb_expr) bs in
  let fs = List.map (fun (id, b) -> let f = declare_function st cx id b in Hashtbl.replace st.ivals (key id) (Fun f); export into `Val id (`Val (Fun f)); f, b) funs in
  let gs = List.map (fun (id, b) -> let g = new_glob st cx (Ident.name id) in let v = Val (mk V (Glob g)) in Hashtbl.replace st.ivals (key id) v; export into `Val id (`Val v); g, b) others in
  List.iter
    (fun (f, b) ->
      define_function st cx f b;
      st.pending <- List.filter (fun g -> g != f) st.pending;
      add st b.vb_loc (Function f))
    fs;
  if gs <> [] then begin
    let n = fresh_name st cx.prefix "do" in
    let xs = List.map (fun (g, b) -> Check.see_pat b.vb_pat; let x = coerce V (exp st { cx with owner = Names.ident (Ident.name (match b.vb_pat.pat_desc with Tpat_var (id, _, _) -> id | _ -> assert false)) } b.vb_expr) in g, rec_shape l b x, x) gs in
    let now, later = first_computed xs in
    let all f l k = List.fold_right (fun x k -> seq (f x) k) l k in
    let e =
      all (fun (g, s, _) -> mk U (SetGlob (g, mk V (StandIn s)))) later
        (all (fun (g, _, x) -> mk U (SetGlob (g, x))) now (all (fun (g, _, x) -> complete (mk V (Glob g)) x) later unit_))
    in
    add st at (Effect (cx.prefix ^ "." ^ n, e));
    add st Location.none (Slots (List.map fst gs))
  end

(** Counts the definitions of each name in a structure, so that the last one gets the plain name. *)
and scan st prefix l =
  let count n =
    let k = prefix ^ "." ^ n in
    Hashtbl.replace st.later k (1 + try Hashtbl.find st.later k with Not_found -> 0)
  in
  List.iter
    (fun it ->
      match it.str_desc with
      | Tstr_value (_, l) -> List.iter (fun id -> count (Ident.name id)) (let_bound_idents l)
      | Tstr_exception { tyexn_constructor = c; _ } -> count (Ident.name c.ext_id)
      | Tstr_typext t -> List.iter (fun c -> count (Ident.name c.ext_id)) t.tyext_constructors
      | _ -> ())
    l

(* ---------------------------------------------------------------- compilation units *)

(** All names that were given, of functions, values, labels and constructors. *)
let names : (string, unit) Hashtbl.t = Hashtbl.create 20000

let new_state src = { src; ivals = Hashtbl.create 500; imods = Hashtbl.create 50; iexts = Hashtbl.create 50; iclasses = Hashtbl.create 10; smeths = Hashtbl.create 10; ameths = Hashtbl.create 10; svars = Hashtbl.create 10; tpaths = Hashtbl.create 100; entries = []; pending = []; used = Hashtbl.create 500; later = Hashtbl.create 200 }

(** Notes for every type of the unit in which modules it is. *)
let find_types st tree =
  let path = ref [] in
  let here = Hashtbl.create 50 in
  let rec place = function
    | Path.Pident id when Ident.persistent id -> Some (Ident.name id, [])
    | Path.Pident id -> Option.map (fun p -> st.src.Load.uname, p) (Hashtbl.find_opt here (key id))
    | Path.Pdot (p, n) -> Option.map (fun (u, l) -> u, l @ [ n ]) (place p)
    | Path.Papply (p, _) -> place p
    | Path.Pextra_ty _ -> None
  in
  let rec source m =
    match m.mod_desc with
    | Tmod_ident (p, _) -> place (let env = Load.env m.mod_env in try Env.normalize_module_path None env p with Not_found -> p)
    | Tmod_apply (f, _, _) | Tmod_apply_unit f | Tmod_constraint (f, _, _, _) -> source f
    | _ -> None
  in
  let note m = Option.iter (fun s -> Hashtbl.add same_as (st.src.Load.uname, !path) s) (source m) in
  let inside n f = let p = !path in path := p @ [ n ]; f (); path := p in
  let d = Tast_iterator.default_iterator in
  let it =
    { d with
      type_declaration =
        (fun it t ->
          let p = !path @ [ Ident.name t.typ_id ] in
          Hashtbl.replace st.tpaths (key t.typ_id) p;
          (* It may stand in a signature that the module gets. *)
          List.iter (fun (p, n, u, _) -> Hashtbl.replace places u (st.src.Load.uname, p, n)) (parts_of_type p t.typ_type.type_kind);
          d.type_declaration it t);
      module_binding =
        (fun it b ->
          match b.mb_id with
          | Some id -> inside (Ident.name id) (fun () -> Hashtbl.replace here (key id) !path; note b.mb_expr; d.module_binding it b)
          | None -> d.module_binding it b);
      structure_item = (fun it i -> (match i.str_desc with Tstr_include { incl_mod; _ } -> note incl_mod | _ -> ()); d.structure_item it i);
      module_declaration = (fun it b -> match b.md_id with Some id -> inside (Ident.name id) (fun () -> d.module_declaration it b) | None -> d.module_declaration it b);
      module_type_declaration = (fun it b -> inside (Ident.name b.mtd_id) (fun () -> d.module_type_declaration it b));
      (* What is declared in an expression has no name outside of it. *)
      expr = (fun it e -> if List.mem "" !path then d.expr it e else inside "" (fun () -> d.expr it e));
    }
  in
  match tree with
  | Cmt_format.Implementation s -> it.structure it s
  | Cmt_format.Interface s -> it.signature it s
  | _ -> ()

let unit_ (src : Load.source) : entry list =
  let first = !counter in
  let local s = let n = String.length src.space in if n > 0 && Prims.starts s (src.space ^ ".") then String.sub s (n + 1) (String.length s - n - 1) else s in
  local_ := local;
  current := src.uname;
  let st = new_state src in
  let prefix = if src.space = "" then src.short else src.space ^ "." ^ src.short in
  let m = new_modul prefix in
  Hashtbl.replace units src.uname m;
  let cx = { prefix; owner = ""; static = true; path = Some (Pident (Ident.create_persistent src.uname)) } in
  find_types st src.tree;
  (match src.tree with
  | Cmt_format.Implementation s ->
      scan st prefix s.str_items;
      top_items st cx m s.str_items
  | Cmt_format.Interface s ->
      (* A module with types only. *)
      List.iter
        (fun it ->
          match it.sig_desc with
          | Tsig_type (_, ds) -> types st cx it.sig_loc ds
          | Tsig_value { val_val = { val_kind = Val_prim p; _ }; val_id; _ } -> Hashtbl.replace m.vals (Ident.name val_id) (Ext p)
          | Tsig_module { md_id = Some id; md_type = { mty_desc = Tmty_alias (p, _); mty_env; _ }; _ } -> Hashtbl.replace m.mods (Ident.name id) (Later (fun () -> resolve_module st mty_env p))
          | _ -> ())
        s.sig_items
  | _ -> failwith (src.uname ^ ": no typed tree of the whole unit"));
  (match src.tree with Cmt_format.Implementation s -> Check.looked_at s | _ -> ());
  Hashtbl.replace Check.of_unit src.uname (first, !counter);
  Hashtbl.iter (fun n () -> Hashtbl.replace names n ()) st.used;
  List.rev st.entries
let () = force_ := fun st a -> force st a.loc (coerce V a)
