package com.spacecuriosity.app.orbit;

/**
 * Near-Earth SGP4 orbit propagation (WGS-72, "improved" mode), following Vallado's reference
 * implementation as used by satellite.js on the SpaceCuriosity orbital tracker. Only near-Earth
 * orbits (period under 225 minutes) are supported, which covers the ISS and Tiangong.
 *
 * Positions come out in kilometres in the TEME frame; {@link #geodetic} turns one into latitude,
 * longitude and height above the WGS-84 ellipsoid.
 */
public final class Sgp4 {
    // WGS-72 constants, as the published two-line elements assume.
    private static final double MU = 398600.8;
    private static final double RE = 6378.135;
    private static final double XKE = 60.0 / Math.sqrt(RE * RE * RE / MU);
    private static final double J2 = 0.001082616;
    private static final double J3 = -0.00000253881;
    private static final double J4 = -0.00000165597;
    private static final double J3OJ2 = J3 / J2;
    private static final double X2O3 = 2.0 / 3.0;
    private static final double TWO_PI = 2.0 * Math.PI;
    private static final double DEG = Math.PI / 180.0;
    private static final double XPDOTP = 1440.0 / TWO_PI;

    /** Two-line elements, parsed and initialised for propagation. */
    public static final class Satellite {
        public final int catalogNumber;
        /** Element epoch as a Julian date (UTC). */
        public final double epochJd;
        /** Element epoch in milliseconds since 1970. */
        public final long epochMillis;
        /** Orbital period in minutes. */
        public final double periodMinutes;
        public final double inclinationDeg;

        final double bstar, ecco, argpo, inclo, mo, noUnkozai, nodeo;
        final boolean isimp;
        final double aycof, con41, cc1, cc4, cc5, d2, d3, d4, delmo, eta, argpdot, omgcof, sinmao,
            t2cof, t3cof, t4cof, t5cof, x1mth2, x7thm1, mdot, nodedot, xlcof, xmcof, nodecf;

        Satellite(int catalogNumber, double epochJd, double bstar, double ecco, double argpo, double inclo,
                  double mo, double noKozai, double nodeo) {
            this.catalogNumber = catalogNumber;
            this.epochJd = epochJd;
            this.epochMillis = Math.round((epochJd - 2440587.5) * 86400000.0);
            this.bstar = bstar;
            this.ecco = ecco;
            this.argpo = argpo;
            this.inclo = inclo;
            this.mo = mo;
            this.nodeo = nodeo;
            this.inclinationDeg = inclo / DEG;

            // initl: recover the original mean motion and semi-major axis from the Kozai mean motion.
            double eccsq = ecco * ecco;
            double omeosq = 1.0 - eccsq;
            double rteosq = Math.sqrt(omeosq);
            double cosio = Math.cos(inclo);
            double cosio2 = cosio * cosio;
            double ak = Math.pow(XKE / noKozai, X2O3);
            double d1 = 0.75 * J2 * (3.0 * cosio2 - 1.0) / (rteosq * omeosq);
            double del = d1 / (ak * ak);
            double adel = ak * (1.0 - del * del - del * (1.0 / 3.0 + 134.0 * del * del / 81.0));
            del = d1 / (adel * adel);
            double no = noKozai / (1.0 + del);
            this.noUnkozai = no;
            this.periodMinutes = TWO_PI / no;
            if (periodMinutes >= 225.0) throw new IllegalArgumentException("Deep-space orbits are not supported");

            double ao = Math.pow(XKE / no, X2O3);
            double sinio = Math.sin(inclo);
            double po = ao * omeosq;
            double con42 = 1.0 - 5.0 * cosio2;
            this.con41 = -con42 - cosio2 - cosio2;
            double posq = po * po;
            double rp = ao * (1.0 - ecco);

            // sgp4init
            this.isimp = rp < (220.0 / RE + 1.0);
            double ss = 78.0 / RE + 1.0;
            double qzms2t = Math.pow((120.0 - 78.0) / RE, 4);
            double sfour = ss;
            double qzms24 = qzms2t;
            double perige = (rp - 1.0) * RE;
            if (perige < 156.0) {
                sfour = perige - 78.0;
                if (perige < 98.0) sfour = 20.0;
                qzms24 = Math.pow((120.0 - sfour) / RE, 4);
                sfour = sfour / RE + 1.0;
            }
            double pinvsq = 1.0 / posq;
            double tsi = 1.0 / (ao - sfour);
            this.eta = ao * ecco * tsi;
            double etasq = eta * eta;
            double eeta = ecco * eta;
            double psisq = Math.abs(1.0 - etasq);
            double coef = qzms24 * Math.pow(tsi, 4);
            double coef1 = coef / Math.pow(psisq, 3.5);
            double cc2 = coef1 * no * (ao * (1.0 + 1.5 * etasq + eeta * (4.0 + etasq))
                + 0.375 * J2 * tsi / psisq * con41 * (8.0 + 3.0 * etasq * (8.0 + etasq)));
            this.cc1 = bstar * cc2;
            double cc3 = 0.0;
            if (ecco > 1.0e-4) cc3 = -2.0 * coef * tsi * J3OJ2 * no * sinio / ecco;
            this.x1mth2 = 1.0 - cosio2;
            this.cc4 = 2.0 * no * coef1 * ao * omeosq * (eta * (2.0 + 0.5 * etasq) + ecco * (0.5 + 2.0 * etasq)
                - J2 * tsi / (ao * psisq) * (-3.0 * con41 * (1.0 - 2.0 * eeta + etasq * (1.5 - 0.5 * eeta))
                + 0.75 * x1mth2 * (2.0 * etasq - eeta * (1.0 + etasq)) * Math.cos(2.0 * argpo)));
            this.cc5 = 2.0 * coef1 * ao * omeosq * (1.0 + 2.75 * (etasq + eeta) + eeta * etasq);
            double cosio4 = cosio2 * cosio2;
            double temp1 = 1.5 * J2 * pinvsq * no;
            double temp2 = 0.5 * temp1 * J2 * pinvsq;
            double temp3 = -0.46875 * J4 * pinvsq * pinvsq * no;
            this.mdot = no + 0.5 * temp1 * rteosq * con41 + 0.0625 * temp2 * rteosq * (13.0 - 78.0 * cosio2 + 137.0 * cosio4);
            this.argpdot = -0.5 * temp1 * con42 + 0.0625 * temp2 * (7.0 - 114.0 * cosio2 + 395.0 * cosio4)
                + temp3 * (3.0 - 36.0 * cosio2 + 49.0 * cosio4);
            double xhdot1 = -temp1 * cosio;
            this.nodedot = xhdot1 + (0.5 * temp2 * (4.0 - 19.0 * cosio2) + 2.0 * temp3 * (3.0 - 7.0 * cosio2)) * cosio;
            this.omgcof = bstar * cc3 * Math.cos(argpo);
            this.xmcof = ecco > 1.0e-4 ? -X2O3 * coef * bstar / eeta : 0.0;
            this.nodecf = 3.5 * omeosq * xhdot1 * cc1;
            this.t2cof = 1.5 * cc1;
            if (Math.abs(cosio + 1.0) > 1.5e-12) {
                this.xlcof = -0.25 * J3OJ2 * sinio * (3.0 + 5.0 * cosio) / (1.0 + cosio);
            } else {
                this.xlcof = -0.25 * J3OJ2 * sinio * (3.0 + 5.0 * cosio) / 1.5e-12;
            }
            this.aycof = -0.5 * J3OJ2 * sinio;
            double delmotemp = 1.0 + eta * Math.cos(mo);
            this.delmo = delmotemp * delmotemp * delmotemp;
            this.sinmao = Math.sin(mo);
            this.x7thm1 = 7.0 * cosio2 - 1.0;

            if (!isimp) {
                double cc1sq = cc1 * cc1;
                this.d2 = 4.0 * ao * tsi * cc1sq;
                double temp = d2 * tsi * cc1 / 3.0;
                this.d3 = (17.0 * ao + sfour) * temp;
                this.d4 = 0.5 * temp * ao * tsi * (221.0 * ao + 31.0 * sfour) * cc1;
                this.t3cof = d2 + 2.0 * cc1sq;
                this.t4cof = 0.25 * (3.0 * d3 + cc1 * (12.0 * d2 + 10.0 * cc1sq));
                this.t5cof = 0.2 * (3.0 * d4 + 12.0 * cc1 * d3 + 6.0 * d2 * d2 + 15.0 * cc1sq * (2.0 * d2 + cc1sq));
            } else {
                this.d2 = 0.0;
                this.d3 = 0.0;
                this.d4 = 0.0;
                this.t3cof = 0.0;
                this.t4cof = 0.0;
                this.t5cof = 0.0;
            }
        }
    }

    /** Position (km) and velocity (km/s) in the TEME frame. */
    public static final class State {
        public final double x, y, z, vx, vy, vz;

        State(double x, double y, double z, double vx, double vy, double vz) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.vx = vx;
            this.vy = vy;
            this.vz = vz;
        }

        /** Speed relative to the Earth's centre, in km/h. */
        public double speedKmh() {
            return Math.sqrt(vx * vx + vy * vy + vz * vz) * 3600.0;
        }
    }

    /** Latitude and longitude in degrees, height in km. */
    public static final class Geodetic {
        public final double latitudeDeg, longitudeDeg, heightKm;

        Geodetic(double latitudeDeg, double longitudeDeg, double heightKm) {
            this.latitudeDeg = latitudeDeg;
            this.longitudeDeg = longitudeDeg;
            this.heightKm = heightKm;
        }
    }

    private Sgp4() {}

    /** True when a TLE line's last digit matches its checksum. */
    public static boolean checksumOk(String line) {
        if (line == null || line.length() < 69) return false;
        int sum = 0;
        for (int i = 0; i < 68; i++) {
            char c = line.charAt(i);
            if (c >= '0' && c <= '9') sum += c - '0';
            else if (c == '-') sum += 1;
        }
        char last = line.charAt(68);
        return last >= '0' && last <= '9' && (last - '0') == sum % 10;
    }

    /** Parses two-line elements; throws IllegalArgumentException when they are malformed. */
    public static Satellite parse(String line1, String line2) {
        if (line1 == null || line2 == null) throw new IllegalArgumentException("Missing element line");
        String l1 = line1.trim();
        String l2 = line2.trim();
        if (!l1.startsWith("1 ") || !l2.startsWith("2 ")) throw new IllegalArgumentException("Not a two-line element set");
        if (!checksumOk(l1) || !checksumOk(l2)) throw new IllegalArgumentException("Element checksum failed");
        int catalog = Integer.parseInt(l1.substring(2, 7).trim());
        if (Integer.parseInt(l2.substring(2, 7).trim()) != catalog) throw new IllegalArgumentException("Lines are for different objects");

        int year2 = Integer.parseInt(l1.substring(18, 20).trim());
        double epochDays = Double.parseDouble(l1.substring(20, 32).trim());
        double bstar = exponentField(l1.substring(53, 61));

        double inclo = Double.parseDouble(l2.substring(8, 16).trim()) * DEG;
        double nodeo = Double.parseDouble(l2.substring(17, 25).trim()) * DEG;
        double ecco = Double.parseDouble("0." + l2.substring(26, 33).trim());
        double argpo = Double.parseDouble(l2.substring(34, 42).trim()) * DEG;
        double mo = Double.parseDouble(l2.substring(43, 51).trim()) * DEG;
        double noKozai = Double.parseDouble(l2.substring(52, 63).trim()) / XPDOTP;
        if (noKozai <= 0.0 || ecco < 0.0 || ecco >= 1.0) throw new IllegalArgumentException("Elements out of range");

        int year = year2 < 57 ? 2000 + year2 : 1900 + year2;
        double epochJd = julianDayJan1(year) + epochDays - 1.0;
        return new Satellite(catalog, epochJd, bstar, ecco, argpo, inclo, mo, noKozai, nodeo);
    }

    /** "-11606-4" style field: sign, five mantissa digits with an implied leading point, signed exponent. */
    private static double exponentField(String field) {
        String f = field.trim();
        if (f.isEmpty()) return 0.0;
        char sign = '+';
        if (f.charAt(0) == '-' || f.charAt(0) == '+') {
            sign = f.charAt(0);
            f = f.substring(1);
        }
        int expAt = Math.max(f.lastIndexOf('-'), f.lastIndexOf('+'));
        if (expAt <= 0) return 0.0;
        double mantissa = Double.parseDouble("0." + f.substring(0, expAt).trim());
        int exponent = Integer.parseInt(f.substring(expAt).replace("+", ""));
        double value = mantissa * Math.pow(10.0, exponent);
        return sign == '-' ? -value : value;
    }

    private static double julianDayJan1(int year) {
        return 367.0 * year - Math.floor(7.0 * year * 0.25) + 30.0 + 1.0 + 1721013.5;
    }

    /** Julian date for a moment in milliseconds since 1970. */
    public static double julianDate(long millis) {
        return millis / 86400000.0 + 2440587.5;
    }

    /** Propagates to a moment; returns null when the elements no longer describe a valid orbit. */
    public static State propagate(Satellite s, long millis) {
        return propagateMinutes(s, (julianDate(millis) - s.epochJd) * 1440.0);
    }

    /** Propagates {@code tsince} minutes from the element epoch; null for an invalid or decayed orbit. */
    public static State propagateMinutes(Satellite s, double tsince) {
        double t = tsince;
        double xmdf = s.mo + s.mdot * t;
        double argpdf = s.argpo + s.argpdot * t;
        double nodedf = s.nodeo + s.nodedot * t;
        double argpm = argpdf;
        double mm = xmdf;
        double t2 = t * t;
        double nodem = nodedf + s.nodecf * t2;
        double tempa = 1.0 - s.cc1 * t;
        double tempe = s.bstar * s.cc4 * t;
        double templ = s.t2cof * t2;

        if (!s.isimp) {
            double delomg = s.omgcof * t;
            double delmtemp = 1.0 + s.eta * Math.cos(xmdf);
            double delm = s.xmcof * (delmtemp * delmtemp * delmtemp - s.delmo);
            double temp = delomg + delm;
            mm = xmdf + temp;
            argpm = argpdf - temp;
            double t3 = t2 * t;
            double t4 = t3 * t;
            tempa = tempa - s.d2 * t2 - s.d3 * t3 - s.d4 * t4;
            tempe = tempe + s.bstar * s.cc5 * (Math.sin(mm) - s.sinmao);
            templ = templ + s.t3cof * t3 + t4 * (s.t4cof + t * s.t5cof);
        }

        double nm = s.noUnkozai;
        double em = s.ecco;
        double inclm = s.inclo;
        if (nm <= 0.0) return null;
        double am = Math.pow(XKE / nm, X2O3) * tempa * tempa;
        nm = XKE / Math.pow(am, 1.5);
        em = em - tempe;
        if (em >= 1.0 || em < -0.001) return null;
        if (em < 1.0e-6) em = 1.0e-6;
        mm = mm + s.noUnkozai * templ;
        double xlm = mm + argpm + nodem;

        nodem = nodem % TWO_PI;
        argpm = argpm % TWO_PI;
        xlm = xlm % TWO_PI;
        mm = (xlm - argpm - nodem) % TWO_PI;

        double sinim = Math.sin(inclm);
        double cosim = Math.cos(inclm);

        // Long-period periodics.
        double ep = em;
        double axnl = ep * Math.cos(argpm);
        double temp = 1.0 / (am * (1.0 - ep * ep));
        double aynl = ep * Math.sin(argpm) + temp * s.aycof;
        double xl = mm + argpm + nodem + temp * s.xlcof * axnl;

        // Kepler's equation.
        double u = (xl - nodem) % TWO_PI;
        double eo1 = u;
        double tem5 = 9999.9;
        double sineo1 = 0.0;
        double coseo1 = 0.0;
        for (int ktr = 1; Math.abs(tem5) >= 1.0e-12 && ktr <= 10; ktr++) {
            sineo1 = Math.sin(eo1);
            coseo1 = Math.cos(eo1);
            tem5 = 1.0 - coseo1 * axnl - sineo1 * aynl;
            tem5 = (u - aynl * coseo1 + axnl * sineo1 - eo1) / tem5;
            if (Math.abs(tem5) >= 0.95) tem5 = tem5 > 0.0 ? 0.95 : -0.95;
            eo1 = eo1 + tem5;
        }

        // Short-period periodics.
        double ecose = axnl * coseo1 + aynl * sineo1;
        double esine = axnl * sineo1 - aynl * coseo1;
        double el2 = axnl * axnl + aynl * aynl;
        double pl = am * (1.0 - el2);
        if (pl < 0.0) return null;
        double rl = am * (1.0 - ecose);
        double rdotl = Math.sqrt(am) * esine / rl;
        double rvdotl = Math.sqrt(pl) / rl;
        double betal = Math.sqrt(1.0 - el2);
        temp = esine / (1.0 + betal);
        double sinu = am / rl * (sineo1 - aynl - axnl * temp);
        double cosu = am / rl * (coseo1 - axnl + aynl * temp);
        double su = Math.atan2(sinu, cosu);
        double sin2u = (cosu + cosu) * sinu;
        double cos2u = 1.0 - 2.0 * sinu * sinu;
        temp = 1.0 / pl;
        double temp1 = 0.5 * J2 * temp;
        double temp2 = temp1 * temp;

        double mrt = rl * (1.0 - 1.5 * temp2 * betal * s.con41) + 0.5 * temp1 * s.x1mth2 * cos2u;
        su = su - 0.25 * temp2 * s.x7thm1 * sin2u;
        double xnode = nodem + 1.5 * temp2 * cosim * sin2u;
        double xinc = inclm + 1.5 * temp2 * cosim * sinim * cos2u;
        double mvt = rdotl - nm * temp1 * s.x1mth2 * sin2u / XKE;
        double rvdot = rvdotl + nm * temp1 * (s.x1mth2 * cos2u + 1.5 * s.con41) / XKE;

        double sinsu = Math.sin(su);
        double cossu = Math.cos(su);
        double snod = Math.sin(xnode);
        double cnod = Math.cos(xnode);
        double sini = Math.sin(xinc);
        double cosi = Math.cos(xinc);
        double xmx = -snod * cosi;
        double xmy = cnod * cosi;
        double ux = xmx * sinsu + cnod * cossu;
        double uy = xmy * sinsu + snod * cossu;
        double uz = sini * sinsu;
        double vx = xmx * cossu - cnod * sinsu;
        double vy = xmy * cossu - snod * sinsu;
        double vz = sini * cossu;

        if (mrt < 1.0) return null; // decayed
        double vkmpersec = RE * XKE / 60.0;
        return new State(
            mrt * ux * RE, mrt * uy * RE, mrt * uz * RE,
            (mvt * ux + rvdot * vx) * vkmpersec,
            (mvt * uy + rvdot * vy) * vkmpersec,
            (mvt * uz + rvdot * vz) * vkmpersec
        );
    }

    /** Greenwich mean sidereal time in radians for a Julian date (UT1 ≈ UTC). */
    public static double gmst(double jd) {
        double tut1 = (jd - 2451545.0) / 36525.0;
        double temp = -6.2e-6 * tut1 * tut1 * tut1 + 0.093104 * tut1 * tut1
            + (876600.0 * 3600.0 + 8640184.812866) * tut1 + 67310.54841;
        temp = (temp * DEG / 240.0) % TWO_PI;
        if (temp < 0.0) temp += TWO_PI;
        return temp;
    }

    /** Converts a TEME position at a moment into latitude, longitude and height on the WGS-84 ellipsoid. */
    public static Geodetic geodetic(State state, long millis) {
        double a = 6378.137;
        double b = 6356.7523142;
        double f = (a - b) / a;
        double e2 = 2.0 * f - f * f;
        double r = Math.sqrt(state.x * state.x + state.y * state.y);
        double lon = Math.atan2(state.y, state.x) - gmst(julianDate(millis));
        while (lon < -Math.PI) lon += TWO_PI;
        while (lon > Math.PI) lon -= TWO_PI;
        double lat = Math.atan2(state.z, r);
        double c = 1.0;
        for (int k = 0; k < 20; k++) {
            double sinLat = Math.sin(lat);
            c = 1.0 / Math.sqrt(1.0 - e2 * sinLat * sinLat);
            lat = Math.atan2(state.z + a * c * e2 * sinLat, r);
        }
        double height = r / Math.cos(lat) - a * c;
        return new Geodetic(lat / DEG, lon / DEG, height);
    }

    /** The point on Earth with the Sun overhead at a moment: {latitude, longitude} in degrees. */
    public static double[] subsolarPoint(long millis) {
        double jd = julianDate(millis);
        double n = jd - 2451545.0;
        double meanLon = (280.460 + 0.9856474 * n) % 360.0;
        double meanAnomaly = Math.toRadians((357.528 + 0.9856003 * n) % 360.0);
        double eclipticLon = Math.toRadians(meanLon + 1.915 * Math.sin(meanAnomaly) + 0.020 * Math.sin(2.0 * meanAnomaly));
        double obliquity = Math.toRadians(23.439 - 0.0000004 * n);
        double declination = Math.asin(Math.sin(obliquity) * Math.sin(eclipticLon));
        double rightAscension = Math.atan2(Math.cos(obliquity) * Math.sin(eclipticLon), Math.cos(eclipticLon));
        double lon = Math.toDegrees(rightAscension - gmst(jd));
        while (lon < -180.0) lon += 360.0;
        while (lon > 180.0) lon -= 360.0;
        return new double[] { Math.toDegrees(declination), lon };
    }
}
