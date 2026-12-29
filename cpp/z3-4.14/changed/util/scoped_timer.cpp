/*++
Copyright (c) 2011 Microsoft Corporation

Module Name:

    scoped_timer.cpp

Author:

    Leonardo de Moura (leonardo) 2011-04-26.

--*/

// Changed for the port, where a timer has no thread of its own. Whatever can be stopped asks its `reslimit` all the time whether it may go on, and there the timers that run look at the clock (rlimit.h).
// When the time of one is over, its handler is called, as the thread of the original does. So all that follows from it is the code of the original.
//
// Z3 has a switch for programs without threads, POLLING_TIMER. With it, the limit of one check still counts in the next ones: in a test of Apalache with 7,145 checks, all of them shorter than 0.2 seconds, and a
// limit of one second for each, 17 to 28 ended with "unknown", also with Z3's own code. And only the limit of the solver itself looks at the clock then, not those that hang on it.

#include "util/scoped_timer.h"
#include "util/rlimit.h"
#include <chrono>
#include <climits>

struct scoped_timer_state {
    event_handler *                       eh;
    std::chrono::steady_clock::time_point end;
    bool                                  over;
    scoped_timer_state *                  next;
};

unsigned g_look_after = 0;
void (*g_look)() = nullptr;
// The timers that run, the youngest one first.
static scoped_timer_state * g_running = nullptr;
// Calls that come faster than the clock is read share a look, at most 16 of them.
static unsigned g_every = 1;
static std::chrono::steady_clock::time_point g_last;

void look_at_timers() {
    if (g_look)
        g_look();
    if (!g_running) {
        g_look_after = g_look ? 16 : 0;
        return;
    }
    auto now = std::chrono::steady_clock::now();
    for (scoped_timer_state * s = g_running; s; s = s->next) {
        if (!s->over && now >= s->end) {
            s->over = true;
            s->eh->operator()(TIMEOUT_EH_CALLER);
        }
    }
    auto passed = now - g_last;
    g_last = now;
    if (passed > std::chrono::nanoseconds(100000))
        g_every = 1;
    else if (g_every < 16 && passed < std::chrono::nanoseconds(10000))
        g_every *= 2;
    g_look_after = g_every;
}

scoped_timer::scoped_timer(unsigned ms, event_handler * eh) {
    if (ms == 0 || ms == UINT_MAX)
        return;
    s = new scoped_timer_state;
    init_state(ms, eh);
}

scoped_timer::~scoped_timer() {
    if (!s)
        return;
    scoped_timer_state ** p = &g_running;
    while (*p != s)
        p = &(*p)->next;
    *p = s->next;
    delete s;
    g_look_after = g_running || g_look ? 1 : 0;
}

void scoped_timer::initialize() {
}

void scoped_timer::finalize() {
}

void scoped_timer::init_state(unsigned ms, event_handler * eh) {
    s->eh = eh;
    s->end = std::chrono::steady_clock::now() + std::chrono::milliseconds(ms);
    s->over = false;
    s->next = g_running;
    g_running = s;
    g_look_after = 1;
}
