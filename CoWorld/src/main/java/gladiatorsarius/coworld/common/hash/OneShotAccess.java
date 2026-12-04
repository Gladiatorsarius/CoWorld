package gladiatorsarius.coworld.common.hash;

import org.apache.commons.lang3.mutable.MutableLong;

public interface OneShotAccess {
	MutableLong coworld$oneShotCooldown();
	String coworld$oneShotKind();
	void coworld$bindOneShot(String kind, MutableLong state);
}
