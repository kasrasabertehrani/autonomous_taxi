package infra.controller;

import infra.view.EventLog;
import jason.architecture.AgArch;
import jason.asSemantics.Message;
import jason.asSyntax.Literal;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/*
 Watches the taxi agent: incoming messages and changes of its main beliefs.
 It only reads; it does not change what the agent does.
 */
public class LoggingAgArch extends AgArch {

    private static final String[] WATCHED = {
            "collection_state", "selected_customer", "no_customer_selected",
            "taxi_state", "earned_income"
    };

    private final Set<Message> seen = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Map<String, String> beliefs = new LinkedHashMap<>();
    private boolean wasMoving;

    @Override
    public void checkMail() {
        super.checkMail();
        for (Message message : getTS().getC().getMailBox()) {
            if (seen.add(message)) {
                EventLog.add(EventLog.Kind.MESSAGE,
                        message.getSender() + ": " + message.getPropCont());
            }
        }
    }

    @Override
    public void reasoningCycleStarting() {
        super.reasoningCycleStarting();
        watchBeliefs();
    }

    @Override
    public void reasoningCycleFinished() {
        super.reasoningCycleFinished();
        watchBeliefs();
    }

    private void watchBeliefs() {
        Map<String, String> now = new LinkedHashMap<>();
        boolean moving = false;
        String position = null;
        for (Literal belief : getTS().getAg().getBB()) {
            String name = belief.getFunctor();
            if (name.equals("moving")) {
                moving = true;
            } else if (name.equals("position")) {
                position = withoutSource(belief);
            } else {
                for (String watched : WATCHED) {
                    if (watched.equals(name)) {
                        now.put(name, withoutSource(belief));
                    }
                }
            }
        }
        for (String name : WATCHED) {
            String value = now.get(name);
            if (value != null && !value.equals(beliefs.put(name, value))) {
                EventLog.add(EventLog.Kind.BELIEF, value);
            } else if (value == null) {
                beliefs.remove(name);
            }
        }
        if (wasMoving && !moving && position != null) {
            EventLog.add(EventLog.Kind.BELIEF, position + "  (route finished)");
        }
        wasMoving = moving;
    }

    private static String withoutSource(Literal belief) {
        Literal copy = (Literal) belief.clone();
        copy.clearAnnots();
        return copy.toString();
    }
}
