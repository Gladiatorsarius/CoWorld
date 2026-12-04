package gladiatorsarius.coworld.common.hash;

import org.apache.commons.lang3.mutable.MutableLong;

public interface PoiStrollAccess {
	MutableLong coworld$poiStrollCooldown();
	String coworld$poiStrollKind();
	void coworld$bindPoiStroll(String kind, MutableLong state);
}
