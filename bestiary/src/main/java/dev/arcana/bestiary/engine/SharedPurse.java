package dev.arcana.bestiary.engine;

/** The one purse of everybody in a world. Nothing in it is anyone's: whoever picks up gold fills it, anyone may spend it. */
public final class SharedPurse {

    private int gold;
    private boolean settled;

    public SharedPurse() {
    }

    /** @param settled whether a run has started since there is one purse, see {@link #adopt} */
    public SharedPurse(int gold, boolean settled) {
        this.gold = Math.max(0, gold);
        this.settled = settled;
    }

    public int gold() {
        return gold;
    }

    public boolean settled() {
        return settled;
    }

    public void add(int amount) {
        gold = GoldRules.add(gold, amount);
    }

    /** Takes the whole price or nothing. */
    public boolean spend(int price) {
        if (!GoldRules.canPay(gold, price)) {
            return false;
        }
        gold -= price;
        return true;
    }

    /** A new run starts. */
    public void empty() {
        gold = 0;
        settled = true;
    }

    /**
     * Takes in a purse from the time when each player had their own, unless a run has started since: then that gold would be
     * gone by now too.
     */
    public void adopt(int old) {
        if (!settled) {
            add(Math.max(0, old));
        }
    }
}
